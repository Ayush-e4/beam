import { useId, useRef, useState, type DragEvent } from 'react';

import { Button } from '../../ui/Button';
import { FilesIcon } from '../../ui/icons';

import './dropzone.css';

interface DropZoneProps {
  phoneName: string;
  canSend: boolean;
  /** Why sending is off for now, instead of the phone being away. */
  unavailable?: string;
  onSendFiles: (files: File[]) => Promise<void>;
}

/** Drop files here, or choose them, to beam them to the phone. */
export function DropZone({ phoneName, canSend, unavailable, onSendFiles }: DropZoneProps) {
  const [over, setOver] = useState(false);
  const [problem, setProblem] = useState<string | null>(null);
  const input = useRef<HTMLInputElement>(null);
  const id = useId();

  function send(list: FileList | null) {
    const files = list ? Array.from(list) : [];
    if (files.length === 0 || !canSend) {
      return;
    }
    setProblem(null);
    onSendFiles(files).catch((error: unknown) => {
      console.warn('Sending files failed to start', error);
      setProblem('Couldn’t start sending. Check the phone is still linked, then try again.');
    });
  }

  function onDragOver(event: DragEvent) {
    event.preventDefault();
    event.dataTransfer.dropEffect = canSend ? 'copy' : 'none';
    setOver(true);
  }

  function onDragLeave(event: DragEvent) {
    // Leaving for one of the zone's own children is not leaving the zone.
    if (!event.currentTarget.contains(event.relatedTarget as Node | null)) {
      setOver(false);
    }
  }

  function onDrop(event: DragEvent) {
    event.preventDefault();
    setOver(false);
    send(event.dataTransfer.files);
  }

  const classes = ['dropzone', over && canSend ? 'is-over' : '', canSend ? '' : 'is-off'];

  return (
    <section
      className={classes.filter(Boolean).join(' ')}
      aria-labelledby={`${id}-title`}
      onDragOver={onDragOver}
      onDragLeave={onDragLeave}
      onDrop={onDrop}
    >
      <span className="dropzone__art" aria-hidden="true">
        {canSend && <span className="dropzone__ping motion" />}
        <span className="dropzone__node">
          <FilesIcon size={22} />
        </span>
      </span>
      <h2 id={`${id}-title`} className="dropzone__title">
        {over && canSend ? 'Let go to send' : 'Drop files to send'}
      </h2>
      <p className="dropzone__text">
        {canSend
          ? `They ride the beam to ${phoneName}, end-to-end encrypted. Any size.`
          : (unavailable ?? `${phoneName} isn’t linked. Open Beam on it to send files.`)}
      </p>
      <Button
        variant="laser"
        disabled={!canSend}
        onClick={() => {
          input.current?.click();
        }}
      >
        Choose files
      </Button>
      <input
        ref={input}
        className="visually-hidden"
        type="file"
        multiple
        tabIndex={-1}
        aria-hidden="true"
        onChange={(event) => {
          send(event.target.files);
          event.target.value = '';
        }}
      />
      {problem && (
        <p className="dropzone__problem" role="alert">
          {problem}
        </p>
      )}
    </section>
  );
}
