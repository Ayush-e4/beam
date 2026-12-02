//! Telling a trusted device this device's current name and discovery key, and learning its
//! own. Needed after this device moved to a new discovery generation (a trusted device was
//! removed): until then the devices it kept can't recognise its beacons.

use std::time::Duration;

use beam_core::{Handshake, exchange_hello, tcp};
use tokio::net::lookup_host;
use tokio::time::timeout;

use crate::network::over;
use crate::runtime::run;
use crate::types::peer_key;
use crate::{BeamError, Engine, NetworkFailure, SessionCipher};

/// How long the other device has to answer the hello.
const ANSWER_TIMEOUT: Duration = Duration::from_secs(10);

/// What a trusted device said about itself. Store both with the device.
#[derive(Debug, Clone, PartialEq, Eq, uniffi::Record)]
pub struct PeerIntroduction {
    /// Its name now.
    pub name: String,
    /// The key its beacons are made with now. Secret.
    pub discovery_key: Vec<u8>,
}

#[uniffi::export]
impl Engine {
    /// Sets the name this device gives trusted devices when it refreshes them, or answers
    /// their refresh. Set it before listening.
    pub fn set_device_name(&self, name: String) {
        self.introduction.set_name(name);
    }

    /// Tells the trusted device listening at `host`:`port` this device's name and current
    /// discovery key, and returns its own. The device must trust this one: it answers only
    /// then. `network` is as for [`crate::OutgoingTransfer::send_to`].
    ///
    /// # Errors
    ///
    /// [`BeamError::Network`] if it can't be reached or doesn't answer, [`BeamError::Crypto`]
    /// if it isn't the device with `peer_public_key`, and [`BeamError::Protocol`] if it closes
    /// without answering (it no longer trusts this device) or answers badly.
    #[uniffi::method(default(network = None))]
    pub async fn refresh_peer(
        &self,
        host: String,
        port: u16,
        peer_public_key: Vec<u8>,
        cipher: SessionCipher,
        network: Option<u64>,
    ) -> Result<PeerIntroduction, BeamError> {
        let handle = self.handle()?;
        let peer = peer_key(&peer_public_key)?;
        let identity = self.identity.clone();
        let local = self.introduction.hello(identity.keypair());
        run(&handle, async move {
            let addr = lookup_host((host.as_str(), port))
                .await
                .map_err(beam_core::BeamError::network)?
                .next()
                .ok_or_else(|| BeamError::network(format!("{host} has no address")))?;
            let handshake = Handshake::known_initiator(identity.keypair(), cipher.into(), peer)?;
            let mut conn = tcp::connect_prepared(addr, handshake, over(network)).await?;
            let answer = timeout(ANSWER_TIMEOUT, exchange_hello(&mut conn, &local))
                .await
                .map_err(|_| BeamError::Network {
                    detail: format!("{host} didn't answer"),
                    failure: NetworkFailure::NoAnswer,
                })??;
            Ok(PeerIntroduction {
                name: answer.name,
                discovery_key: answer.discovery_key.as_bytes().to_vec(),
            })
        })
        .await
    }
}
