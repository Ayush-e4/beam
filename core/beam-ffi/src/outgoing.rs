//! Sending: one prepared transfer, sent (and resent after failures) to one device.

use std::future::Future;
use std::sync::{Arc, Mutex, PoisonError};

use beam_core::{Connection, Handshake, Sender, send_transfer_until, tcp};
use tokio::io::{AsyncRead, AsyncWrite};
use tokio::net::lookup_host;
use tokio::runtime::Handle;

use crate::network::over;
use crate::progress::{ProgressListener, reporting};
use crate::runtime::{ByPerson, Stop, run_stoppable};
use crate::types::peer_key;
use crate::{BeamError, DeviceIdentity, SendResult, SessionCipher, TransferSummary};

/// Files ready to send. Its ID stays the same for every attempt, so the receiver resumes.
#[derive(uniffi::Object)]
pub struct OutgoingTransfer {
    handle: Handle,
    identity: Arc<DeviceIdentity>,
    sender: Arc<Mutex<Sender>>,
    summary: TransferSummary,
    /// One attempt at a time; a second call waits for the first to end.
    attempt: Arc<tokio::sync::Mutex<()>>,
    /// Whether the person is cancelling the current attempt.
    pub(crate) by_person: ByPerson,
}

impl std::fmt::Debug for OutgoingTransfer {
    fn fmt(&self, f: &mut std::fmt::Formatter<'_>) -> std::fmt::Result {
        f.debug_struct("OutgoingTransfer")
            .field("transfer_id", &self.summary.transfer_id)
            .finish_non_exhaustive()
    }
}

impl OutgoingTransfer {
    pub(crate) fn new(handle: Handle, identity: Arc<DeviceIdentity>, sender: Sender) -> Arc<Self> {
        let summary = TransferSummary::from(sender.manifest());
        Arc::new(Self {
            handle,
            identity,
            sender: Arc::new(Mutex::new(sender)),
            summary,
            attempt: Arc::default(),
            by_person: ByPerson::default(),
        })
    }
}

#[uniffi::export]
impl OutgoingTransfer {
    /// The files being sent.
    #[must_use]
    pub fn summary(&self) -> TransferSummary {
        self.summary.clone()
    }

    /// Call just before cancelling a send the person stopped: the receiver then hears it was
    /// cancelled. Otherwise cancelling the call (as when Android stops the app) just drops the
    /// connection, and the receiver keeps what arrived for the next attempt.
    pub fn cancel_by_person(&self) {
        self.by_person.set();
    }

    /// Connects to the device at `host`:`port`, which must prove it owns `peer_public_key`,
    /// and sends. Cancelling the call drops the connection; calling again resumes.
    ///
    /// # Errors
    ///
    /// [`BeamError::Network`] if the device is unreachable, doesn't answer within 10 s, or
    /// the link drops (worth retrying). A device without `peer_public_key` can't read the
    /// handshake and hangs up, which also shows as a network error. [`BeamError::Storage`] if
    /// a file changed or can't be read, [`BeamError::Cancelled`] if the receiver cancelled.
    /// `network` (Android's `Network.getNetworkHandle()`) sends the connection over that
    /// network instead of the default one, which may be a VPN that can't reach the device;
    /// elsewhere it is a network error.
    #[uniffi::method(default(network = None))]
    pub async fn send_to(
        &self,
        host: String,
        port: u16,
        peer_public_key: Vec<u8>,
        cipher: SessionCipher,
        progress: Arc<dyn ProgressListener>,
        network: Option<u64>,
    ) -> Result<SendResult, BeamError> {
        let peer = peer_key(&peer_public_key)?;
        let identity = self.identity.clone();
        let connect = async move {
            let addr = lookup_host((host.as_str(), port))
                .await
                .map_err(beam_core::BeamError::network)?
                .next()
                .ok_or_else(|| BeamError::network(format!("{host} has no address")))?;
            let handshake = Handshake::known_initiator(identity.keypair(), cipher.into(), peer)?;
            Ok(tcp::connect_prepared(addr, handshake, over(network)).await?)
        };
        run_stoppable(&self.handle, &self.by_person, |stop| {
            self.sending(connect, progress, stop)
        })
        .await
    }
}

impl OutgoingTransfer {
    /// One attempt: waits for any other attempt to end, connects with `connect` and sends,
    /// reporting to `progress`. Once `stop` is asked for, the receiver hears it was cancelled.
    pub(crate) fn sending<S, C>(
        &self,
        connect: C,
        progress: Arc<dyn ProgressListener>,
        stop: Stop,
    ) -> impl Future<Output = Result<SendResult, BeamError>> + Send + 'static
    where
        S: AsyncRead + AsyncWrite + Unpin + Send + 'static,
        C: Future<Output = Result<Connection<S>, BeamError>> + Send + 'static,
    {
        let sender = self.sender.clone();
        let attempt = self.attempt.clone();
        async move {
            let _one_at_a_time = attempt.lock().await;
            let watched = sender
                .lock()
                .unwrap_or_else(PoisonError::into_inner)
                .progress();
            // Boxed: the transfer's state is large, and callers hold this future.
            let outcome = Box::pin(reporting(watched, progress, async {
                let mut conn = connect.await?;
                let stopped = stop.requested();
                Ok::<_, BeamError>(send_transfer_until(&mut conn, &sender, stopped).await?)
            }))
            .await?;
            Ok(outcome.into())
        }
    }
}
