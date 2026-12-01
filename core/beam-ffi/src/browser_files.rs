//! Files with the browser on the other end of a clipboard link. Each transfer travels on a
//! stream of its own in the browser's WebTransport session (see `protocol.md`, More streams
//! in a browser's session): the browser opens one to send, this device opens one to send to
//! it. On every stream the browser runs Noise IK for this device's key, and only the linked
//! browser's key is accepted.

use std::net::IpAddr;
use std::sync::Arc;
use std::time::Duration;

use beam_core::webtransport::{BrowserSession, BrowserStream};
use beam_core::{Cipher, Connection, Handshake, PublicKey, confirm_received, read_offer};
use tokio::runtime::Handle;
use tokio::time::timeout;

use crate::finished::Finished;
use crate::incoming::{IncomingOffer, Link, PeerIo, Sender};
use crate::{BeamError, DeviceIdentity};

/// How long the browser has to finish the handshake on a new stream.
const HANDSHAKE_TIME: Duration = Duration::from_secs(10);
/// How long the browser has to send its offer once the stream is set up.
const OFFER_TIME: Duration = Duration::from_secs(30);

/// What a clipboard link with a browser needs to move files on further streams.
pub(crate) struct BrowserFiles {
    pub(crate) session: BrowserSession,
    pub(crate) identity: Arc<DeviceIdentity>,
    pub(crate) cipher: Cipher,
    /// The browser the link is with.
    pub(crate) browser: PublicKey,
    /// Where the browser connected from, as offers record it.
    pub(crate) from: IpAddr,
    pub(crate) finished: Arc<Finished>,
}

impl BrowserFiles {
    /// The next offer the browser makes. Streams that fail their handshake, belong to another
    /// key or never send a valid offer are dropped; a repeat of a transfer already saved is
    /// confirmed so the browser finishes, and not handed out again.
    pub(crate) async fn next_offer(&self, handle: Handle) -> Result<Arc<IncomingOffer>, BeamError> {
        loop {
            let stream = self.session.accept_stream().await?;
            let Ok(Ok(mut conn)) = timeout(HANDSHAKE_TIME, self.establish(stream)).await else {
                continue;
            };
            let Ok(Ok(manifest)) = timeout(OFFER_TIME, read_offer(&mut conn)).await else {
                continue;
            };
            if self.finished.contains(manifest.transfer_id()) {
                // If this fails, the browser asks again on its next attempt.
                let _ = confirm_received(&mut conn, &manifest).await;
                continue;
            }
            let sender = Sender {
                ip: self.from,
                trusted: true,
                gate: Arc::default(),
            };
            let finished = self.finished.clone();
            return Ok(IncomingOffer::new(handle, conn, manifest, finished, sender));
        }
    }

    /// Opens a stream to the browser and sets it up for sending.
    pub(crate) async fn open(&self) -> Result<Link, BeamError> {
        let stream = self.session.open_stream().await?;
        timeout(HANDSHAKE_TIME, self.establish(stream))
            .await
            .map_err(|_| BeamError::network("the browser didn't answer on a new stream"))?
    }

    /// Answers the browser's Noise IK on `stream` and checks it is the linked browser.
    async fn establish(&self, stream: BrowserStream) -> Result<Link, BeamError> {
        let handshake = Handshake::known_responder(self.identity.keypair(), self.cipher)?;
        let stream: Box<dyn PeerIo> = Box::new(stream);
        let conn = Connection::establish(stream, handshake).await?;
        if conn.peer() != self.browser {
            return Err(BeamError::Crypto {
                detail: "another device answered on the browser's session".into(),
            });
        }
        Ok(conn)
    }
}
