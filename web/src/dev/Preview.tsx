import { useState } from 'react';

import { App, type AppActions } from '../app/App';

import './preview.css';
import { SAMPLE_CLIPS } from './clipSamples';
import { SAMPLE_TRANSFERS } from './fileSamples';
import { SCENARIOS } from './samples';

const log: AppActions = {
  newCode: () => {
    console.warn('preview: new code');
  },
  ensureCode: () => undefined,
  confirmPhone: (name) => {
    console.warn('preview: confirm', name);
  },
  rejectPhone: () => {
    console.warn('preview: reject');
  },
  sendText: (text) => {
    console.warn('preview: send text', text);
    return new Promise((resolve) => setTimeout(resolve, 600));
  },
  sendImage: (image) => {
    console.warn('preview: send image', image.name);
    return new Promise((resolve) => setTimeout(resolve, 600));
  },
  sendFiles: (files) => {
    console.warn('preview: send files', files.length);
    return Promise.resolve();
  },
  cancelTransfer: (id) => {
    console.warn('preview: cancel', id);
  },
  saveTransfer: (id) => {
    console.warn('preview: save', id);
    return new Promise((resolve) => setTimeout(resolve, 800));
  },
  dismissTransfer: (id) => {
    console.warn('preview: dismiss', id);
  },
  acceptOffer: () => {
    console.warn('preview: accept offer');
  },
  declineOffer: () => {
    console.warn('preview: decline offer');
  },
};

/** Dev-only: the app in any state, with sample data, picked from a menu in the corner. */
export default function Preview({ thisDevice }: { thisDevice: string }) {
  const [index, setIndex] = useState(0);
  const scenario = SCENARIOS[index] ?? SCENARIOS[0];
  if (!scenario) {
    throw new Error('The preview has no scenarios');
  }

  return (
    <>
      <App
        link={scenario.link}
        pairing={scenario.pairing}
        clips={scenario.clips ?? SAMPLE_CLIPS}
        transfers={scenario.transfers ?? SAMPLE_TRANSFERS}
        offer={scenario.offer ?? null}
        filesReady
        thisDevice={thisDevice}
        actions={log}
      />
      <label className="preview-picker">
        <span>Preview</span>
        <select
          value={index}
          onChange={(event) => {
            setIndex(Number(event.target.value));
          }}
        >
          {SCENARIOS.map((item, itemIndex) => (
            <option key={item.name} value={itemIndex}>
              {item.name}
            </option>
          ))}
        </select>
      </label>
    </>
  );
}
