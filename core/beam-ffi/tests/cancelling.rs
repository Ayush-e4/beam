//! Stopping a transfer part way: the other device hears "cancelled" only when the person
//! stopped it. When Android stops the app, the link just drops and the transfer resumes.

// Test code reports a broken setup by panicking.
#![allow(clippy::unwrap_used, clippy::panic)]

mod support;

use beam_ffi::{BeamError, SendResult};

use support::{MIB, Recorder, Setup, assert_same, setup};

/// The phone stops its receive once 16 MiB are in, as when the app cancels the coroutine,
/// after saying the person did it when `by_person`. Returns what the laptop heard.
async fn receive_stopped_part_way(
    t: &Setup,
    outgoing: &beam_ffi::OutgoingTransfer,
    by_person: bool,
) -> Result<SendResult, BeamError> {
    let partial = Recorder::watching(16 * MIB as u64);
    let stop = async {
        let offer = t.listener.next_offer().await.unwrap();
        if by_person {
            offer.cancel_by_person(); // used by the cancel that ends the select below
        }
        tokio::select! {
            _ = t.accept(&offer, partial.clone()) => panic!("finished before the stop"),
            () = partial.passed.notified() => {}
        }
    };
    let (first, ()) = tokio::join!(t.send(outgoing, Recorder::watching(0)), stop);
    first
}

/// Sends `outgoing` again and checks the phone starts from what it kept.
async fn resumes(t: &Setup, outgoing: &beam_ffi::OutgoingTransfer) {
    let total = outgoing.summary().total_bytes;
    let resumed = Recorder::watching(0);
    let receive = async {
        let offer = t.listener.next_offer().await.unwrap();
        t.accept(&offer, resumed.clone()).await
    };
    let (second, _) = tokio::join!(t.send(outgoing, Recorder::watching(0)), receive);
    assert_eq!(second.unwrap(), SendResult::Delivered);
    assert!(resumed.first().0 > 0, "resumed from {:?}", resumed.first());
    assert_eq!(resumed.last(), (total, total));
    assert_same(&t.source, &t.inbox.join("album"));
}

#[tokio::test(flavor = "multi_thread", worker_threads = 2)]
async fn a_receive_the_person_cancels_tells_the_sender_and_resumes_later() {
    let t = setup(96 * MIB).await;
    let source = t.source.to_string_lossy().into_owned();
    let outgoing = t.laptop.engine.prepare_send(vec![source]).await.unwrap();

    let first = receive_stopped_part_way(&t, &outgoing, true).await;
    assert!(
        matches!(first, Err(BeamError::Cancelled { .. })),
        "the laptop hears it was cancelled, not that the network failed: {first:?}"
    );
    resumes(&t, &outgoing).await;
}

#[tokio::test(flavor = "multi_thread", worker_threads = 2)]
async fn a_receive_android_stops_drops_the_link_so_the_sender_tries_again() {
    let t = setup(96 * MIB).await;
    let source = t.source.to_string_lossy().into_owned();
    let outgoing = t.laptop.engine.prepare_send(vec![source]).await.unwrap();

    let first = receive_stopped_part_way(&t, &outgoing, false).await;
    assert!(
        matches!(first, Err(BeamError::Network { .. })),
        "the laptop sees the link drop, so it keeps the send to try again: {first:?}"
    );
    resumes(&t, &outgoing).await;
}

#[tokio::test(flavor = "multi_thread", worker_threads = 2)]
async fn a_send_android_stops_drops_the_link_without_cancelling() {
    let t = setup(96 * MIB).await;
    let source = t.source.to_string_lossy().into_owned();
    let outgoing = t.laptop.engine.prepare_send(vec![source]).await.unwrap();

    // The laptop's send is cancelled once 16 MiB are out, without the person saying so.
    let out = Recorder::watching(16 * MIB as u64);
    let send = async {
        tokio::select! {
            _ = t.send(&outgoing, out.clone()) => panic!("finished before the stop"),
            () = out.passed.notified() => {}
        }
    };
    let receive = async {
        let offer = t.listener.next_offer().await.unwrap();
        let inbox = t.inbox.to_string_lossy().into_owned();
        offer.accept(inbox, Vec::new(), Recorder::watching(0)).await
    };
    let ((), received) = tokio::join!(send, receive);
    assert!(
        matches!(received, Err(BeamError::Network { .. })),
        "the phone sees the link drop, not a cancel: {received:?}"
    );
    resumes(&t, &outgoing).await;
}
