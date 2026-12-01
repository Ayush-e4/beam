//! Stopping a transfer on purpose, such as when the person cancels it. Dropping a transfer's
//! future only cuts the connection, which the peer can't tell from the network failing. These
//! run the transfer until `stop` resolves instead, then send `CANCEL`, so the peer ends it as
//! cancelled ([`BeamError::Cancelled`]). The receiver keeps its part either way: a later offer
//! of the same transfer still resumes.

use std::future::{Future, poll_fn};
use std::path::PathBuf;
use std::pin::pin;
use std::sync::{Arc, Mutex};
use std::task::Poll;

use tokio::io::{AsyncRead, AsyncWrite};

use super::{SendOutcome, TRANSFER_STREAM, receive_transfer_noting, send_transfer};
use crate::frame::{Frame, FrameType};
use crate::manifest::TransferId;
use crate::messages::{Reason, encode_reason};
use crate::{BeamError, Connection, Receiver, Result, Sender};

/// [`send_transfer`] until `stop` resolves; then the receiver is told it was cancelled.
///
/// # Errors
///
/// As for [`send_transfer`], and [`BeamError::Cancelled`] once stopped.
pub async fn send_transfer_until<S, F>(
    conn: &mut Connection<S>,
    sender: &Arc<Mutex<Sender>>,
    stop: F,
) -> Result<SendOutcome>
where
    S: AsyncRead + AsyncWrite + Unpin,
    F: Future<Output = ()>,
{
    let transfer_id = super::lock(sender).manifest().transfer_id();
    let finished = first(send_transfer(conn, sender), stop).await;
    match finished {
        Some(result) => result,
        None => stopped(conn, transfer_id).await,
    }
}

/// [`receive_transfer_noting`] until `stop` resolves; then the sender is told it was
/// cancelled.
///
/// # Errors
///
/// As for [`receive_transfer_noting`], and [`BeamError::Cancelled`] once stopped.
pub async fn receive_transfer_until<S, F, D>(
    conn: &mut Connection<S>,
    receiver: Receiver,
    saved: D,
    stop: F,
) -> Result<Vec<PathBuf>>
where
    S: AsyncRead + AsyncWrite + Unpin,
    F: Future<Output = ()>,
    D: FnOnce(&[PathBuf]),
{
    let transfer_id = receiver.manifest().transfer_id();
    let finished = first(receive_transfer_noting(conn, receiver, saved), stop).await;
    match finished {
        Some(result) => result,
        None => stopped(conn, transfer_id).await,
    }
}

/// Tells the peer the transfer was cancelled, as far as the connection still allows, then
/// reads (and drops) what the peer still sends until it hangs up: a peer blocked writing to a
/// side that stopped reading would never get to read `CANCEL`. Bound this with a timeout
/// where the peer may never hang up.
async fn stopped<S: AsyncRead + AsyncWrite + Unpin, T>(
    conn: &mut Connection<S>,
    transfer_id: TransferId,
) -> Result<T> {
    let payload = encode_reason(transfer_id, Reason::UserDeclined);
    if let Ok(frame) = Frame::new(FrameType::Cancel, TRANSFER_STREAM, payload) {
        // Best effort: the connection may already be gone, and stopped is stopped.
        if conn.send(&frame).await.is_ok() && conn.close().await.is_ok() {
            while let Ok(Some(_)) = conn.recv().await {}
        }
    }
    Err(BeamError::Cancelled)
}

/// `work`'s output, or `None` if `stop` resolved first (then `work` is dropped).
async fn first<T>(work: impl Future<Output = T>, stop: impl Future<Output = ()>) -> Option<T> {
    let mut work = pin!(work);
    let mut stop = pin!(stop);
    poll_fn(|cx| {
        if let Poll::Ready(done) = work.as_mut().poll(cx) {
            return Poll::Ready(Some(done));
        }
        if stop.as_mut().poll(cx).is_ready() {
            return Poll::Ready(None);
        }
        Poll::Pending
    })
    .await
}
