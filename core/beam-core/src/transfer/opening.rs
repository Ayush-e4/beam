//! How a connection to a device's listener opens: with an `OFFER` (a transfer), or with a
//! `HELLO` from a trusted device telling its current name and discovery key (after it moved to
//! a new discovery generation). Anything else is not a Beam peer.

use tokio::io::{AsyncRead, AsyncWrite};

use super::receiver_side::offer_from;
use super::recv_frame;
use crate::frame::FrameType;
use crate::hello::Hello;
use crate::manifest::Manifest;
use crate::{BeamError, Connection, Result};

/// The first message on a listener connection.
#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Opening {
    /// A transfer: the sender's manifest.
    Offer(Manifest),
    /// A trusted device's current name and discovery key; answer with this device's own.
    Hello(Hello),
}

/// Waits for the first message on a listener connection.
///
/// # Errors
///
/// Returns a network error if the connection drops, [`BeamError::Cancelled`] if the sender
/// cancels, and [`BeamError::Malformed`] for a bad offer or hello, or any other first frame.
pub async fn read_opening<S: AsyncRead + AsyncWrite + Unpin>(
    conn: &mut Connection<S>,
) -> Result<Opening> {
    let first = recv_frame(conn).await?;
    match first.frame_type {
        FrameType::Hello => Ok(Opening::Hello(Hello::decode(&first.payload)?)),
        FrameType::Offer => Ok(Opening::Offer(offer_from(conn, first).await?)),
        FrameType::Cancel => Err(BeamError::Cancelled),
        other => Err(BeamError::Malformed(format!(
            "expected an offer or a hello, got {other:?}"
        ))),
    }
}

#[cfg(test)]
mod tests {
    use tokio::io::{DuplexStream, duplex};

    use super::*;
    use crate::discovery::{DISCOVERY_KEY_LEN, DiscoveryKey};
    use crate::frame::Frame;
    use crate::hello::send_hello;
    use crate::manifest::{MIN_CHUNK_SIZE, ManifestItem, TransferId};
    use crate::offer::encode_offer;
    use crate::{Cipher, Handshake, SafePath, StaticKeypair};

    async fn connected() -> (Connection<DuplexStream>, Connection<DuplexStream>) {
        let sender = StaticKeypair::generate().unwrap();
        let receiver = StaticKeypair::generate().unwrap();
        let (a, b) = duplex(64 * 1024);
        let i = Handshake::known_initiator(&sender, Cipher::AesGcm, receiver.public()).unwrap();
        let r = Handshake::known_responder(&receiver, Cipher::AesGcm).unwrap();
        let (a, b) = tokio::join!(Connection::establish(a, i), Connection::establish(b, r));
        (a.unwrap(), b.unwrap())
    }

    fn manifest() -> Manifest {
        let item = ManifestItem {
            item_id: 0,
            path: SafePath::parse("photo.jpg").unwrap(),
            size: 10,
            mime: "image/jpeg".into(),
            modified_at_ms: None,
            chunk_size: MIN_CHUNK_SIZE,
        };
        Manifest::new(TransferId([3; 16]), vec![item], 10).unwrap()
    }

    #[tokio::test]
    async fn a_hello_opens_as_a_hello() {
        let (mut sender, mut receiver) = connected().await;
        let key = DiscoveryKey::from_slice(&[7; DISCOVERY_KEY_LEN]).unwrap();
        let hello = Hello::new("Pixel 9", key);
        send_hello(&mut sender, &hello).await.unwrap();
        assert_eq!(
            read_opening(&mut receiver).await.unwrap(),
            Opening::Hello(hello)
        );
    }

    #[tokio::test]
    async fn an_offer_opens_as_an_offer() {
        let (mut sender, mut receiver) = connected().await;
        for frame in encode_offer(&manifest(), 1).unwrap() {
            sender.send(&frame).await.unwrap();
        }
        assert_eq!(
            read_opening(&mut receiver).await.unwrap(),
            Opening::Offer(manifest())
        );
    }

    #[tokio::test]
    async fn anything_else_is_refused() {
        let (mut sender, mut receiver) = connected().await;
        let ping = Frame::new(FrameType::Ping, 0, vec![1]).unwrap();
        sender.send(&ping).await.unwrap();
        let error = read_opening(&mut receiver).await.unwrap_err();
        assert!(matches!(error, BeamError::Malformed(_)), "{error:?}");
    }
}
