//! The streams of one browser's WebTransport session.
//!
//! A session carries any number of bidirectional streams. The first one the browser opens
//! becomes the [`BrowserStream`] the server hands out; [`BrowserStream::session`] then gives
//! the [`BrowserSession`], through which the phone takes further streams the browser opens
//! ([`BrowserSession::accept_stream`]) or opens its own ([`BrowserSession::open_stream`]).
//! Each stream runs its own Noise handshake, so a stream proves who is on it no matter which
//! side opened it. The clipboard link stays on the first stream while files travel on others.

use std::io;
use std::pin::Pin;
use std::sync::Arc;
use std::task::{Context, Poll};

use bytes::Bytes;
use h3_webtransport::server::AcceptedBi;
use h3_webtransport::stream::BidiStream;
use http::{Response, StatusCode};
use tokio::io::{AsyncRead, AsyncWrite, ReadBuf};

use crate::Result;
use crate::webtransport::{Session, network};

/// A bidirectional stream in a browser's session. It keeps the session open while it lives;
/// hand it to [`crate::Connection::establish`] like a TCP stream.
pub struct BrowserStream {
    stream: BidiStream<h3_quinn::BidiStream<Bytes>, Bytes>,
    session: BrowserSession,
}

impl BrowserStream {
    const fn new(
        stream: BidiStream<h3_quinn::BidiStream<Bytes>, Bytes>,
        session: BrowserSession,
    ) -> Self {
        Self { stream, session }
    }

    /// The session this stream belongs to, for more streams with the same browser.
    #[must_use]
    pub fn session(&self) -> BrowserSession {
        self.session.clone()
    }
}

/// One browser's WebTransport session. Clones share it; it stays open while any clone or
/// stream of it lives.
#[derive(Clone)]
pub struct BrowserSession {
    session: Arc<Session>,
    /// One `accept_stream` at a time: the session wakes a single waiter.
    accepting: Arc<tokio::sync::Mutex<()>>,
}

impl BrowserSession {
    pub(crate) fn new(session: Arc<Session>) -> Self {
        Self {
            session,
            accepting: Arc::default(),
        }
    }

    /// Waits for the next stream the browser opens. Calls made at once take turns.
    ///
    /// # Errors
    ///
    /// A network error once the browser closed its session or the connection failed.
    pub async fn accept_stream(&self) -> Result<BrowserStream> {
        let _turn = self.accepting.lock().await;
        loop {
            match self.session.accept_bi().await.map_err(network)? {
                Some(AcceptedBi::BidiStream(_, stream)) => {
                    return Ok(BrowserStream::new(stream, self.clone()));
                }
                // A plain HTTP request inside the session: not something Beam serves.
                Some(AcceptedBi::Request(_, mut stream)) => {
                    let refused = Response::builder()
                        .status(StatusCode::NOT_FOUND)
                        .body(())
                        .map_err(network)?;
                    stream.send_response(refused).await.map_err(network)?;
                }
                None => return Err(network("the browser closed its session")),
            }
        }
    }

    /// Opens a stream to the browser, which finds it among the session's incoming streams.
    ///
    /// # Errors
    ///
    /// A network error if the session is closed or the browser allows no more streams.
    pub async fn open_stream(&self) -> Result<BrowserStream> {
        let id = self.session.session_id();
        let stream = self.session.open_bi(id).await.map_err(network)?;
        Ok(BrowserStream::new(stream, self.clone()))
    }
}

impl AsyncRead for BrowserStream {
    fn poll_read(
        mut self: Pin<&mut Self>,
        cx: &mut Context<'_>,
        buf: &mut ReadBuf<'_>,
    ) -> Poll<io::Result<()>> {
        Pin::new(&mut self.stream).poll_read(cx, buf)
    }
}

impl AsyncWrite for BrowserStream {
    fn poll_write(
        mut self: Pin<&mut Self>,
        cx: &mut Context<'_>,
        buf: &[u8],
    ) -> Poll<io::Result<usize>> {
        Pin::new(&mut self.stream).poll_write(cx, buf)
    }

    fn poll_flush(mut self: Pin<&mut Self>, cx: &mut Context<'_>) -> Poll<io::Result<()>> {
        Pin::new(&mut self.stream).poll_flush(cx)
    }

    fn poll_shutdown(mut self: Pin<&mut Self>, cx: &mut Context<'_>) -> Poll<io::Result<()>> {
        Pin::new(&mut self.stream).poll_shutdown(cx)
    }
}
