//! Plays the phone app for the browser files end-to-end test, through the same calls the
//! Android app makes: pairs with the browser showing `code` and links, then, while the link
//! stays open:
//!
//! 1. accepts the browser's first offer into `inbox`;
//! 2. declines its second offer;
//!    - with `BEAM_PEER_CANCEL=1`, then accepts a third offer slowly, so the browser can
//!      cancel it part way, and says how it ended;
//! 3. sends `paths` to the browser;
//! 4. checks the link still carries the clipboard, and waits for the browser to stop it.
//!
//! ```text
//! cargo run -p beam-ffi --example browser_files_peer -- 'BEAM1:…' inbox/ notes.txt
//! OFFER sealed=01a4…
//! LINKED
//! OFFERED files=1 bytes=6291456 trusted=true
//! RECEIVED files=1
//! DECLINED files=1
//! CANCELLED files=1            (with BEAM_PEER_CANCEL=1)
//! SENT Delivered
//! CLIP text=still linked
//! ENDED clean
//! ```
#![allow(clippy::print_stdout)] // printing is how it reports to the test

use std::fmt::Write as _;
use std::sync::Arc;
use std::time::Duration;

use beam_ffi::{
    BeamError, ClipBody, DeclineReason, DeviceIdentity, Engine, ProgressListener, SendResult,
};

/// Progress isn't checked here; the web tests check it on the browser's side.
struct Quiet;

impl ProgressListener for Quiet {
    fn on_progress(&self, _bytes_done: u64, _bytes_total: u64) {}
}

/// Receives slowly: each progress report holds up this single-threaded peer for a moment,
/// leaving the browser time to cancel.
struct Slow;

impl ProgressListener for Slow {
    fn on_progress(&self, _bytes_done: u64, _bytes_total: u64) {
        std::thread::sleep(Duration::from_millis(SLOW_MS));
    }
}

const SLOW_MS: u64 = 40;

#[tokio::main(flavor = "current_thread")]
async fn main() -> Result<(), BeamError> {
    let mut args = std::env::args().skip(1);
    let usage = || BeamError::Protocol {
        detail: "usage: browser_files_peer <code> <inbox> <path>...".into(),
    };
    let code = args.next().ok_or_else(usage)?;
    let inbox = args.next().ok_or_else(usage)?;
    let paths: Vec<String> = args.collect();
    let engine = Engine::new(DeviceIdentity::generate()?)?;
    let pairing = engine.pair_with_browser(code).await?;
    println!(
        "OFFER sealed={}",
        hex(&pairing.offer(vec!["127.0.0.1".into()])?)
    );
    pairing.wait_for_browser("Test phone".into()).await?;
    let link = pairing.link().await?;
    drop(pairing);
    println!("LINKED");

    let offer = link.next_offer().await?;
    let summary = offer.summary();
    println!(
        "OFFERED files={} bytes={} trusted={}",
        summary.items.len(),
        summary.total_bytes,
        offer.from_trusted_device()
    );
    let saved = offer
        .accept(inbox.clone(), Vec::new(), Arc::new(Quiet))
        .await?;
    println!("RECEIVED files={}", saved.len());

    let second = link.next_offer().await?;
    second.decline(DeclineReason::UserDeclined).await?;
    println!("DECLINED files={}", second.summary().items.len());

    if std::env::var("BEAM_PEER_CANCEL").is_ok_and(|value| value == "1") {
        let third = link.next_offer().await?;
        let files = third.summary().items.len();
        match third
            .accept(inbox.clone(), Vec::new(), Arc::new(Slow))
            .await
        {
            Err(BeamError::Cancelled { .. }) => println!("CANCELLED files={files}"),
            Err(error) => println!("ENDED OTHERWISE {error}"),
            Ok(_) => println!("RECEIVED ALL files={files}"),
        }
    }

    let transfer = engine.prepare_send(paths).await?;
    match link.send_files(transfer, Arc::new(Quiet)).await? {
        SendResult::Delivered => println!("SENT Delivered"),
        SendResult::Declined { reason } => println!("SENT Declined {reason:?}"),
    }

    match link.next_clip().await? {
        Some(clip) => match clip.body {
            ClipBody::Text { text } => println!("CLIP text={text}"),
            ClipBody::Image { .. } => println!("CLIP image"),
        },
        None => println!("ENDED before the clipboard item"),
    }
    match link.next_clip().await {
        Ok(None) => println!("ENDED clean"),
        Ok(Some(_)) => println!("ENDED with an unexpected item"),
        Err(error) => println!("ENDED {error}"),
    }
    Ok(())
}

fn hex(bytes: &[u8]) -> String {
    bytes.iter().fold(String::new(), |mut out, byte| {
        let _ = write!(out, "{byte:02x}"); // writing to a String can't fail
        out
    })
}
