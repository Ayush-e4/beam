import type { ClipEntry } from './model';

/** What a click on Copy puts on the clipboard: the code if there is one, else the item. */
export async function writeClip(entry: ClipEntry, clipboard: Clipboard): Promise<void> {
  if (entry.image) {
    const blob = await (await fetch(entry.image.url)).blob();
    await clipboard.write([new ClipboardItem({ [blob.type]: blob })]);
    return;
  }
  const text = entry.code ?? entry.text;
  if (text === undefined) {
    throw new Error('This item has nothing to copy');
  }
  await clipboard.writeText(text);
}
