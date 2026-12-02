//! Runs engine work on the engine's own tokio runtime, whatever executor awaits it.
//!
//! UniFFI drives exported futures from Kotlin coroutines. Each call spawns its work on the
//! engine runtime and awaits the task; when the coroutine is cancelled UniFFI drops the
//! future, and dropping it aborts the task, which drops its connection. Transfers resume from
//! their journal on the next attempt.
//!
//! Transfers run with [`run_stoppable`] instead. Dropping the future after the person cancelled
//! ([`ByPerson`]) asks the work to stop, so it can tell the other device the transfer was
//! cancelled, and aborts it only if it hasn't ended [`STOP_GRACE`] later. Dropping it for any
//! other reason (Android stopping the app) aborts at once, as [`run`] does: the other device
//! sees the link drop, and the transfer resumes.

use std::future::Future;
use std::sync::Arc;
use std::sync::atomic::{AtomicBool, Ordering};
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
    /// Resolves once stopping is asked for. The asking side going away without asking is not
    /// a request: that happens when the caller is cancelled but not by the person, and then
    /// the work is aborted instead and must not tell the other device it was cancelled.
    pub(crate) async fn requested(self) {
        if self.0.await.is_err() {
            std::future::pending::<()>().await;
        }
    }
}

/// Whether the next cancel of a transfer's call is the person's. Set before cancelling the
/// call; the cancel uses it up.
#[derive(Clone, Debug, Default)]
pub(crate) struct ByPerson(Arc<AtomicBool>);

impl ByPerson {
    /// The person is cancelling: the other device should hear so.
    pub(crate) fn set(&self) {
        self.0.store(true, Ordering::SeqCst);
    }

    /// Whether the person cancelled, clearing it for the next call.
    fn take(&self) -> bool {
        self.0.swap(false, Ordering::SeqCst)
    }
}

/// When dropped after the person cancelled, asks the task to stop, then aborts it if it is
/// still running after [`STOP_GRACE`]; when dropped otherwise, aborts it at once.
struct StopOnDrop<T> {
    task: JoinHandle<T>,
    stop: Option<oneshot::Sender<()>>,
    handle: Handle,
    by_person: ByPerson,
}

impl<T> Drop for StopOnDrop<T> {
    fn drop(&mut self) {
        let by_person = self.by_person.take();
        if self.task.is_finished() {
            return;
        }
        if !by_person {
            self.task.abort(); // the link just drops, so the transfer resumes later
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

/// Like [`run`], for work that should end cleanly when the person cancels: `work` gets a
/// [`Stop`] that resolves when the caller is cancelled after `by_person` was set.
pub(crate) async fn run_stoppable<T, W, F>(
    handle: &Handle,
    by_person: &ByPerson,
    work: W,
) -> Result<T, BeamError>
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
        by_person: by_person.clone(),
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

#[cfg(test)]
mod tests {
    use std::time::Duration;

    use tokio::sync::oneshot;
    use tokio::time::timeout;

    use super::Stop;

    #[tokio::test]
    async fn a_stop_is_requested_only_when_asked() {
        let (ask, requested) = oneshot::channel();
        ask.send(()).unwrap();
        assert!(
            timeout(Duration::from_secs(1), Stop(requested).requested())
                .await
                .is_ok()
        );

        // Cancelled but not by the person: the asking side is dropped without asking.
        let (ask, requested) = oneshot::channel::<()>();
        drop(ask);
        let waited = timeout(Duration::from_millis(100), Stop(requested).requested()).await;
        assert!(waited.is_err(), "a dropped asker must not count as a stop");
    }
}
