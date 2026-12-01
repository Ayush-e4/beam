//! Plays the phone for the browser engine's end-to-end tests: reads the invite a browser
//! shows, serves WebTransport and prints the sealed offer it would post in the signaling room
//! (hex), pairs as the device that scanned the code and swaps names, then either echoes every
//! frame back until the browser closes, sends files to it, or receives files from it.
//!
//! ```text
//! cargo run -p beam-core --example webtransport_peer -- 'BEAM1:…'
//! OFFER sealed=01a4…
//! PAIRED code=042 917
//! BROWSER name=Test browser
//! ECHOED frames=4
//!
//! cargo run -p beam-core --example webtransport_peer -- 'BEAM1:…' send trip/ notes.txt
//! …
//! SENT outcome=Delivered ms=812
//!
//! cargo run -p beam-core --example webtransport_peer -- 'BEAM1:…' receive inbox/ [--decline]
//! …
//! OFFERED files=3 bytes=25165824
//! RECEIVED files=3 ms=640
//!
//! cargo run -p beam-core --example webtransport_peer -- 'BEAM1:…' streams inbox/ trip/
//! …
//! STREAM opened_by=browser
//! OFFERED files=1 bytes=1048576
//! RECEIVED files=1 ms=40
//! STREAM opened_by=phone
//! SENT outcome=Delivered ms=35
//! ```
//!
//! In `streams` mode the first stream stays open, as the clipboard link does, while the
//! browser sends on a stream it opens and then receives on one this peer opens; afterwards
//! the first stream echoes, to show it kept working.

use std::fmt::Write as _;
use std::net::{Ipv4Addr, SocketAddr};
use std::path::{Path, PathBuf};
use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

use beam_core::messages::Reason;
use beam_core::webtransport::{BrowserSession, BrowserStream, WebTransportServer};
use beam_core::{
    BeamError, Cipher, Connection, DiscoveryKey, Handshake, Hello, PairingInvite, PublicKey,
    Receiver, Result, Role, Sender, SignalFrom, SignalMessage, SignalSeal, StaticKeypair,
    exchange_hello, prepare_transfer, read_offer, receive_transfer, reject_offer, send_transfer,
};

/// The name this peer gives when pairing.
const NAME: &str = "Test phone";

/// How long to stay up after the echo, for the last acknowledgements to cross.
const LINGER: Duration = Duration::from_secs(1);

#[tokio::main(flavor = "current_thread")]
async fn main() -> Result<()> {
    let mut args = std::env::args().skip(1);
    let usage = "usage: webtransport_peer <invite> \
        [send <path>... | receive <dir> [--decline] | streams <dir> <path>...]";
    let text = args
        .next()
        .ok_or_else(|| BeamError::Malformed(usage.into()))?;
    let mode = match args.next().as_deref() {
        None => Mode::Echo,
        Some("send") => Mode::Send(args.map(PathBuf::from).collect()),
        Some("receive") => {
            let dir = args
                .next()
                .ok_or_else(|| BeamError::Malformed(usage.into()))?;
            let decline = args.next().as_deref() == Some("--decline");
            Mode::Receive(PathBuf::from(dir), decline)
        }
        Some("streams") => {
            let dir = args
                .next()
                .ok_or_else(|| BeamError::Malformed(usage.into()))?;
            Mode::Streams(PathBuf::from(dir), args.map(PathBuf::from).collect())
        }
        Some(_) => return Err(BeamError::Malformed(usage.into())),
    };
    let invite = PairingInvite::decode(&text)?;
    let local = StaticKeypair::generate()?;

    let server = WebTransportServer::bind(SocketAddr::from((Ipv4Addr::LOCALHOST, 0)))?;
    let offer = SignalMessage::Offer {
        hints: vec![server.local_addr()?],
        certificate_hash: server.certificate_hash(),
    };
    let sealed = SignalSeal::for_invite(&invite)?.seal(SignalFrom::Scanner, &offer)?;
    println!("OFFER sealed={}", hex(&sealed));
    let (stream, _) = server.accept().await?;
    let session = stream.session();
    let handshake = Handshake::pairing_scanner(
        &local,
        invite.cipher,
        Role::Responder,
        &invite.token,
        invite.displayer,
    )?;
    let mut connection = Connection::establish(stream, handshake).await?;
    println!("PAIRED code={}", connection.verification_code());
    let hello = Hello::new(NAME, DiscoveryKey::derive(&local, 0));
    let browser = exchange_hello(&mut connection, &hello).await?;
    println!("BROWSER name={}", browser.name);

    match mode {
        Mode::Echo => echo(&mut connection).await?,
        Mode::Send(paths) => send(&mut connection, &paths).await?,
        Mode::Receive(dir, decline) => receive(&mut connection, &dir, decline).await?,
        Mode::Streams(dir, paths) => {
            let browser = connection.peer();
            let known = Known {
                local: &local,
                cipher: invite.cipher,
                browser,
            };
            streams(&known, &session, &dir, &paths).await?;
            echo(&mut connection).await?;
        }
    }
    // Linger so the browser's close is acknowledged. Not until idle: Chrome keeps the QUIC
    // connection open after its session ends, which would take the full idle timeout.
    let _ = tokio::time::timeout(LINGER, server.wait_idle()).await;
    Ok(())
}

/// What to do once paired.
enum Mode {
    Echo,
    Send(Vec<PathBuf>),
    /// Into the folder; or decline the offer.
    Receive(PathBuf, bool),
    /// Receive into the folder on a stream the browser opens, then send the paths on one
    /// this peer opens, keeping the first stream open.
    Streams(PathBuf, Vec<PathBuf>),
}

/// What a further stream's handshake needs: this peer's keys, the pairing's cipher and the
/// browser it paired with.
struct Known<'a> {
    local: &'a StaticKeypair,
    cipher: Cipher,
    browser: PublicKey,
}

/// Receives on a stream the browser opens, then sends on one this peer opens.
async fn streams(
    known: &Known<'_>,
    session: &BrowserSession,
    dir: &Path,
    paths: &[PathBuf],
) -> Result<()> {
    let mut incoming = known.establish(session.accept_stream().await?).await?;
    println!("STREAM opened_by=browser");
    receive(&mut incoming, dir, false).await?;
    let mut outgoing = known.establish(session.open_stream().await?).await?;
    println!("STREAM opened_by=phone");
    send(&mut outgoing, paths).await
}

impl Known<'_> {
    /// Runs Noise IK on `stream` as the responder and checks it is the paired browser.
    async fn establish(&self, stream: BrowserStream) -> Result<Connection<BrowserStream>> {
        let handshake = Handshake::known_responder(self.local, self.cipher)?;
        let connection = Connection::establish(stream, handshake).await?;
        if connection.peer() != self.browser {
            return Err(BeamError::Handshake(
                "another device on the browser's session".into(),
            ));
        }
        Ok(connection)
    }
}

/// Echoes every frame until the browser closes, then closes too.
async fn echo<S>(connection: &mut Connection<S>) -> Result<()>
where
    S: tokio::io::AsyncRead + tokio::io::AsyncWrite + Unpin,
{
    let mut frames = 0;
    while let Some(frame) = connection.recv().await? {
        connection.send(&frame).await?;
        frames += 1;
    }
    connection.close().await?;
    println!("ECHOED frames={frames}");
    Ok(())
}

/// Offers `paths` and sends them if the browser accepts.
async fn send<S>(connection: &mut Connection<S>, paths: &[PathBuf]) -> Result<()>
where
    S: tokio::io::AsyncRead + tokio::io::AsyncWrite + Unpin,
{
    let sender = Arc::new(Mutex::new(Sender::new(prepare_transfer(paths)?)));
    let started = Instant::now();
    let outcome = send_transfer(connection, &sender).await?;
    println!(
        "SENT outcome={outcome:?} ms={}",
        started.elapsed().as_millis()
    );
    Ok(())
}

/// Receives what the browser offers into `dir`, or declines it.
async fn receive<S>(connection: &mut Connection<S>, dir: &Path, decline: bool) -> Result<()>
where
    S: tokio::io::AsyncRead + tokio::io::AsyncWrite + Unpin,
{
    let manifest = read_offer(connection).await?;
    let bytes: u64 = manifest.items().iter().map(|item| item.size).sum();
    println!("OFFERED files={} bytes={bytes}", manifest.items().len());
    if decline {
        let transfer_id = manifest.transfer_id();
        return reject_offer(connection, transfer_id, Reason::UserDeclined).await;
    }
    let started = Instant::now();
    let saved = receive_transfer(connection, Receiver::open(manifest, dir, &[])?).await?;
    println!(
        "RECEIVED files={} ms={}",
        saved.len(),
        started.elapsed().as_millis()
    );
    Ok(())
}

fn hex(bytes: &[u8]) -> String {
    bytes.iter().fold(String::new(), |mut out, byte| {
        let _ = write!(out, "{byte:02x}");
        out
    })
}
