//! A declined offer's link stays open until the sender has had the answer. Firefox loses an
//! answer whose WebTransport stream goes away right after it; over TCP, a link dropped too soon
//! shows as the sender's next writes being refused.

// Test code reports a broken setup by panicking.
#![allow(clippy::unwrap_used, clippy::panic)]

mod support;

use std::sync::{Arc, Mutex};
use std::time::Duration;

use beam_core::frame::{Frame, FrameType};
use beam_core::handshake::{Cipher, Handshake};
use beam_core::keys::PublicKey;
use beam_core::messages::Reason;
use beam_core::{SendOutcome, Sender, prepare_transfer, send_transfer, tcp};
use beam_ffi::DeclineReason;
use support::{MIB, setup};

#[tokio::test(flavor = "multi_thread", worker_threads = 2)]
async fn a_declined_link_stays_open_for_the_sender() {
    let t = setup(MIB).await;
    let phone_key: [u8; 32] = t.phone.identity.public_key().try_into().unwrap();
    let handshake = Handshake::known_initiator(
        t.laptop.identity.keypair(),
        Cipher::ChaChaPoly,
        PublicKey::from_bytes(phone_key),
    )
    .unwrap();
    let addr = format!("127.0.0.1:{}", t.listener.port()).parse().unwrap();
    let mut conn = tcp::connect(addr, handshake).await.unwrap();
    let sender = Arc::new(Mutex::new(Sender::new(
        prepare_transfer(std::slice::from_ref(&t.source)).unwrap(),
    )));
    let decline = async {
        let offer = t.listener.next_offer().await.unwrap();
        offer.decline(DeclineReason::UserDeclined).await.unwrap();
    };
    let (outcome, ()) = tokio::join!(send_transfer(&mut conn, &sender), decline);
    assert!(
        matches!(outcome, Ok(SendOutcome::Rejected(Reason::UserDeclined))),
        "{outcome:?}"
    );

    // The phone has answered and `decline` has returned. A sender that keeps writing (as a
    // browser may, before it reads the answer) must still find the link there.
    for _ in 0..3 {
        let ping = Frame::new(FrameType::Ping, 0, Vec::new()).unwrap();
        conn.send(&ping).await.unwrap();
        tokio::time::sleep(Duration::from_millis(100)).await;
    }
    conn.close().await.unwrap();
}
