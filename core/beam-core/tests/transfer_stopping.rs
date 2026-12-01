//! Stopping a transfer on purpose ends it as cancelled at both ends, not as a network failure.

// Helpers here are test code too; a failed unwrap is how they report a broken setup.
#![allow(clippy::unwrap_used)]

use std::fs;
use std::net::Ipv4Addr;
use std::sync::{Arc, Mutex};
use std::time::Duration;

use beam_core::tcp::{self, TcpAcceptor};
use beam_core::{
    BeamError, Cipher, Connection, Handshake, Receiver, SendOutcome, Sender, StaticKeypair,
    prepare_transfer, read_offer, receive_transfer_noting, receive_transfer_until, send_transfer,
    send_transfer_until,
};
use tempfile::TempDir;
use tokio::net::TcpStream;

const MIB: usize = 1024 * 1024;

struct Setup {
    _dir: TempDir,
    dest: std::path::PathBuf,
    sender: Arc<Mutex<Sender>>,
}

/// One 48 MiB file: big enough that stopping lands part way.
fn setup() -> Setup {
    let dir = TempDir::new().unwrap();
    let source = dir.path().join("video.bin");
    let dest = dir.path().join("inbox");
    fs::create_dir_all(&dest).unwrap();
    let mut bytes = vec![0; 48 * MIB];
    blake3::Hasher::new().finalize_xof().fill(&mut bytes);
    fs::write(&source, bytes).unwrap();
    let prepared = prepare_transfer(std::slice::from_ref(&source)).unwrap();
    Setup {
        _dir: dir,
        dest,
        sender: Arc::new(Mutex::new(Sender::new(prepared))),
    }
}

async fn tcp_pair() -> (Connection<TcpStream>, Connection<TcpStream>) {
    let (laptop, phone) = (
        StaticKeypair::generate().unwrap(),
        StaticKeypair::generate().unwrap(),
    );
    let acceptor = TcpAcceptor::bind((Ipv4Addr::LOCALHOST, 0).into())
        .await
        .unwrap();
    let addr = acceptor.local_addr().unwrap();
    let i = Handshake::known_initiator(&laptop, Cipher::AesGcm, phone.public()).unwrap();
    let r = Handshake::known_responder(&phone, Cipher::AesGcm).unwrap();
    let (a, b) = tokio::join!(tcp::connect(addr, i), acceptor.accept(r));
    (a.unwrap(), b.unwrap().0)
}

/// Resolves once `sender` has sent something: the transfer is under way.
async fn once_moving(sender: &Arc<Mutex<Sender>>) {
    let progress = sender.lock().unwrap().progress();
    while progress.bytes_done() == 0 {
        tokio::time::sleep(Duration::from_millis(1)).await;
    }
}

#[tokio::test(flavor = "multi_thread", worker_threads = 2)]
async fn a_sender_that_stops_cancels_the_receiver() {
    let s = setup();
    let (mut a, mut b) = tcp_pair().await;
    let dest = s.dest.clone();
    // Each side owns its end, so it hangs up once it has finished, as the apps do.
    let receiving = async move {
        let receiver = Receiver::open(read_offer(&mut b).await?, &dest, &[])?;
        receive_transfer_noting(&mut b, receiver, |_| {}).await
    };
    let sending =
        async move { send_transfer_until(&mut a, &s.sender, once_moving(&s.sender)).await };
    let (sent, received) = tokio::join!(sending, receiving);
    assert!(matches!(sent, Err(BeamError::Cancelled)), "{sent:?}");
    assert!(
        matches!(received, Err(BeamError::Cancelled)),
        "{received:?}"
    );
}

#[tokio::test(flavor = "multi_thread", worker_threads = 2)]
async fn a_receiver_that_stops_cancels_the_sender() {
    let s = setup();
    let (mut a, mut b) = tcp_pair().await;
    let (dest, watched) = (s.dest.clone(), Arc::clone(&s.sender));
    let receiving = async move {
        let receiver = Receiver::open(read_offer(&mut b).await?, &dest, &[])?;
        receive_transfer_until(&mut b, receiver, |_| {}, once_moving(&watched)).await
    };
    let sending = async move { send_transfer(&mut a, &s.sender).await };
    let (sent, received) = tokio::join!(sending, receiving);
    assert!(
        matches!(received, Err(BeamError::Cancelled)),
        "{received:?}"
    );
    assert!(matches!(sent, Err(BeamError::Cancelled)), "{sent:?}");
}

#[tokio::test(flavor = "multi_thread", worker_threads = 2)]
async fn a_transfer_never_stopped_finishes() {
    let s = setup();
    let (mut a, mut b) = tcp_pair().await;
    let receiving = async {
        let receiver = Receiver::open(read_offer(&mut b).await?, &s.dest, &[])?;
        receive_transfer_until(&mut b, receiver, |_| {}, std::future::pending()).await
    };
    let (sent, received) = tokio::join!(
        send_transfer_until(&mut a, &s.sender, std::future::pending()),
        receiving
    );
    assert_eq!(sent.unwrap(), SendOutcome::Delivered);
    assert_eq!(received.unwrap().len(), 1);
}
