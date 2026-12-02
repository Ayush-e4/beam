//! Keeping a link open after the last answer written on it, so the other side gets it.

use std::time::Duration;

use tokio::time::timeout;

use crate::incoming::Link;

/// The longest a link stays open after its last answer, waiting for the other side to end it.
const LINGER: Duration = Duration::from_secs(5);

/// Keeps `conn` open in the background until the other side ends it or [`LINGER`] passes,
/// reading and dropping whatever it still sends. Dropping the link at once can lose the answer
/// just written on it: Firefox drops it when the phone's end of the WebTransport stream goes
/// away right after, and a TCP sender that writes again has the connection reset.
pub(crate) fn linger(mut conn: Link) {
    tokio::spawn(async move {
        // The other side hanging up, a failed read or the time running out all end the wait.
        let _ = timeout(LINGER, async {
            while let Ok(Some(_)) = conn.recv().await {}
        })
        .await;
    });
}
