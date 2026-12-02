//! The exported transfer API, driven the way the app drives it: two engines on loopback.

// Test code reports a broken setup by panicking.
#![allow(clippy::unwrap_used, clippy::panic)]

mod support;

use std::fs;

use beam_ffi::{BeamError, DeclineReason, DeviceIdentity, SendResult};

use support::{CIPHER, MIB, Recorder, assert_same, setup};

#[tokio::test]
async fn a_folder_arrives_with_progress_on_both_sides() {
    let t = setup(9 * MIB).await;
    let source = t.source.to_string_lossy().into_owned();
    let outgoing = t.laptop.engine.prepare_send(vec![source]).await.unwrap();
    let total = outgoing.summary().total_bytes;
    let (sent, received) = (Recorder::watching(0), Recorder::watching(0));

    let receive = async {
        let offer = t.listener.next_offer().await.unwrap();
        assert_eq!(offer.peer_device_id(), t.laptop.identity.device_id());
        assert_eq!(offer.summary(), outgoing.summary());
        t.accept(&offer, received.clone()).await
    };
    let (result, saved) = tokio::join!(t.send(&outgoing, sent.clone()), receive);
    assert_eq!(result.unwrap(), SendResult::Delivered);
    assert_eq!(saved.len(), 51);
    assert_same(&t.source, &t.inbox.join("album"));
    assert_eq!(sent.last(), (total, total));
    assert_eq!(received.last(), (total, total));
}

#[tokio::test]
async fn a_declined_offer_tells_the_sender_why() {
    let t = setup(MIB).await;
    let source = t.source.to_string_lossy().into_owned();
    let outgoing = t.laptop.engine.prepare_send(vec![source]).await.unwrap();
    let decline = async {
        let offer = t.listener.next_offer().await.unwrap();
        offer.decline(DeclineReason::NoSpace).await.unwrap();
        // Answering twice is refused.
        let again = offer.decline(DeclineReason::Busy).await;
        assert!(
            matches!(again, Err(BeamError::Protocol { .. })),
            "{again:?}"
        );
    };
    let (result, ()) = tokio::join!(t.send(&outgoing, Recorder::watching(0)), decline);
    let declined = SendResult::Declined {
        reason: DeclineReason::NoSpace,
    };
    assert_eq!(result.unwrap(), declined);
}

#[tokio::test]
async fn a_device_with_another_key_is_refused() {
    let t = setup(MIB).await;
    let source = t.source.to_string_lossy().into_owned();
    let outgoing = t.laptop.engine.prepare_send(vec![source]).await.unwrap();
    let stranger = DeviceIdentity::generate().unwrap().public_key();
    let port = t.listener.port();
    // The phone is listening, but the handshake is encrypted to the key the laptop expects:
    // a device with another key can't read it and hangs up, so the laptop sees a dropped link
    // and the phone learns nothing.
    let waiting = tokio::spawn({
        let listener = t.listener.clone();
        async move { listener.next_offer().await }
    });
    let result = outgoing
        .send_to(
            "127.0.0.1".into(),
            port,
            stranger,
            CIPHER,
            Recorder::watching(0),
            None,
        )
        .await;
    assert!(
        matches!(result, Err(BeamError::Network { .. })),
        "{result:?}"
    );
    assert!(!waiting.is_finished(), "the phone keeps listening");
    waiting.abort();
}

#[tokio::test(flavor = "multi_thread", worker_threads = 2)]
async fn a_repeated_offer_for_a_saved_transfer_is_confirmed_not_resent() {
    let t = setup(MIB).await;
    let source = t.source.to_string_lossy().into_owned();
    let outgoing = t.laptop.engine.prepare_send(vec![source]).await.unwrap();
    let receive = async {
        let offer = t.listener.next_offer().await.unwrap();
        t.accept(&offer, Recorder::watching(0)).await
    };
    let (first, _) = tokio::join!(t.send(&outgoing, Recorder::watching(0)), receive);
    assert_eq!(first.unwrap(), SendResult::Delivered);

    // As if `done` was lost: the laptop sends again while the phone waits for new offers.
    let waiting = tokio::spawn({
        let listener = t.listener.clone();
        async move { listener.next_offer().await }
    });
    let again = t.send(&outgoing, Recorder::watching(0)).await;
    assert_eq!(again.unwrap(), SendResult::Delivered);
    assert!(!waiting.is_finished(), "the repeat never reached the app");
    waiting.abort();
    assert_eq!(fs::read_dir(&t.inbox).unwrap().count(), 1, "no duplicate");
}
