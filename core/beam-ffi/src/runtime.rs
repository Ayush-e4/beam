//! Runs engine work on the engine's own tokio runtime, whatever executor awaits it.
//!
//! UniFFI drives exported futures from Kotlin coroutines. Each call spawns its work on the
//! engine runtime and awaits the task; when the coroutine is cancelled UniFFI drops the
//! future, and dropping it aborts the task, which drops its connection. Transfers resume from
//! their journal on the next attempt.
//!
//! Transfers run with [`run_stoppable`] instead: dropping the future asks the work to stop, so
//! it can tell the other device the transfer was cancelled, and aborts it only if it hasn't
//! ended [`STOP_GRACE`] later.

use std::future::Future;
use std::time::Duration;

use tokio::runtime::Handle;
use tokio::sync::oneshot;
use tokio::task::JoinHandle;

use crate::BeamError;

/// Aborts the task when dropped, so cancelling the caller cancels the work.
struct AbortOnDrop<T>(JoinHandle<T>);

impl<T> Drop for AbortOnDrop<T> {
    fn drop(&mut self) {
        self.0.abort();
    }
}

/// Spawns `work` on `handle` and waits for it.
pub(crate) async fn run<T, F>(handle: &Handle, work: F) -> Result<T, BeamError>
where
    T: Send + 'static,
    F: Future<Output = Result<T, BeamError>> + Send + 'static,
{
    let mut task = AbortOnDrop(handle.spawn(work));
    joined((&mut task.0).await)
}

/// The work's result, or why its task didn't finish.
fn joined<T>(joined: Result<Result<T, BeamError>, tokio::task::JoinError>) -> Result<T, BeamError> {
    match joined {
        Ok(result) => result,
        Err(error) if error.is_cancelled() => Err(BeamError::Cancelled {
            detail: "the engine shut down".into(),
        }),
        Err(error) => Err(BeamError::Internal {
            detail: format!("engine task failed: {error}"),
        }),
    }
}

/// How long stopped work may take to tell the other device before it is aborted.
const STOP_GRACE: Duration = Duration::from_secs(2);

/// Asked for when the caller of [`run_stoppable`] is cancelled.
pub(crate) struct Stop(oneshot::Receiver<()>);

impl Stop {
    /// Resolves once stopping is asked for.
    pub(crate) async fn requested(self) {
        // An error means the asking side is gone, which asks just the same.
        let _ = self.0.await;
    }
}

/// Asks the task to stop when dropped, then aborts it if it is still running after
/// [`STOP_GRACE`].
struct StopOnDrop<T> {
    task: JoinHandle<T>,
    stop: Option<oneshot::Sender<()>>,
    handle: Handle,
}

impl<T> Drop for StopOnDrop<T> {
    fn drop(&mut self) {
        if self.task.is_finished() {
            return;
        }
        if let Some(stop) = self.stop.take() {
            let _ = stop.send(()); // the work may have ended in the meantime
        }
        let abort = self.task.abort_handle();
        self.handle.spawn(async move {
            tokio::time::sleep(STOP_GRACE).await;
            abort.abort();
        });
    }
}

/// Like [`run`], for work that should end cleanly when the caller is cancelled: `work` gets a
/// [`Stop`] that resolves then.
pub(crate) async fn run_stoppable<T, W, F>(handle: &Handle, work: W) -> Result<T, BeamError>
where
    T: Send + 'static,
    W: FnOnce(Stop) -> F,
    F: Future<Output = Result<T, BeamError>> + Send + 'static,
{
    let (stop, requested) = oneshot::channel();
    let mut task = StopOnDrop {
        task: handle.spawn(work(Stop(requested))),
        stop: Some(stop),
        handle: handle.clone(),
    };
    joined((&mut task.task).await)
}

/// Runs blocking file work off the async threads.
pub(crate) async fn blocking<T, F>(work: F) -> Result<T, BeamError>
where
    T: Send + 'static,
    F: FnOnce() -> beam_core::Result<T> + Send + 'static,
{
    tokio::task::spawn_blocking(work)
        .await
        .map_err(|error| BeamError::Internal {
            detail: format!("file task failed: {error}"),
        })?
        .map_err(BeamError::from)
}
