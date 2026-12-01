import { useState } from 'react';

import { useNow } from '../../app/useNow';
import type { Transfer } from '../../beam/model';
import { ScreenHeader } from '../ScreenHeader';

import { DropZone } from './DropZone';
import { InFlight, InFlightRow } from './InFlight';
import { Landed } from './Landed';
import './files.css';

export interface FilesScreenProps {
  /** Newest first. */
  transfers: Transfer[];
  phoneName: string;
  canSend: boolean;
  /** Why files can't be sent at all yet, when that is the case. */
  unavailable?: string;
  onSendFiles: (files: File[]) => Promise<void>;
  onCancel: (id: string) => void;
  /** Saves received files where the user can see them. Resolves when done or dismissed. */
  onSave: (id: string) => Promise<void>;
  /** Lets received files go without saving them. */
  onDismiss: (id: string) => void;
  clock?: () => number;
}

const REFRESH_MS = 15_000;

/** Send files to the phone, watch them move, and save what the phone sent. */
export function FilesScreen({
  transfers,
  phoneName,
  canSend,
  unavailable,
  onSendFiles,
  onCancel,
  onSave,
  onDismiss,
  clock,
}: FilesScreenProps) {
  const now = useNow(true, clock, REFRESH_MS);
  const [saving, setSaving] = useState<ReadonlySet<string>>(new Set());
  const [saveProblem, setSaveProblem] = useState<string | null>(null);
  const [hero, ...others] = transfers.filter((transfer) => transfer.status === 'moving');
  const finished = transfers.filter((transfer) => transfer.status !== 'moving');

  function save(id: string) {
    setSaveProblem(null);
    setSaving((current) => new Set(current).add(id));
    onSave(id)
      .catch((error: unknown) => {
        console.warn('Saving failed', error);
        setSaveProblem('Couldn’t save the files. Check there is space, then try Save again.');
      })
      .finally(() => {
        setSaving((current) => {
          const next = new Set(current);
          next.delete(id);
          return next;
        });
      });
  }

  return (
    <>
      <ScreenHeader title="Files">
        Any size, original quality, straight between your devices.
      </ScreenHeader>
      <div className="files">
        <div className="files__main">
          {hero && <InFlight transfer={hero} phoneName={phoneName} onCancel={onCancel} />}
          {others.length > 0 && (
            <ul className="files__others" aria-label="Also in flight">
              {others.map((transfer) => (
                <InFlightRow
                  key={transfer.id}
                  transfer={transfer}
                  phoneName={phoneName}
                  onCancel={onCancel}
                />
              ))}
            </ul>
          )}
          {saveProblem && (
            <p className="files__problem" role="alert">
              {saveProblem}
            </p>
          )}
          {finished.length > 0 && (
            <Landed
              transfers={finished}
              phoneName={phoneName}
              now={now}
              saving={saving}
              onSave={save}
              onDismiss={onDismiss}
            />
          )}
          {transfers.length === 0 && (
            <section className="files__empty" aria-labelledby="files-empty-title">
              <h2 id="files-empty-title" className="files__empty-title">
                No files yet
              </h2>
              <p className="files__empty-text">
                Files you send land on {phoneName}. Files sent from {phoneName} show up here, ready
                to save.
              </p>
            </section>
          )}
        </div>
        <div className="files__side">
          <DropZone
            phoneName={phoneName}
            canSend={canSend}
            onSendFiles={onSendFiles}
            {...(unavailable === undefined ? {} : { unavailable })}
          />
        </div>
      </div>
    </>
  );
}
