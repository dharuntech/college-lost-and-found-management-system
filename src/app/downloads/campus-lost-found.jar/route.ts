import { createReadStream } from 'node:fs';
import { stat } from 'node:fs/promises';
import { homedir } from 'node:os';
import { join } from 'node:path';
import { Readable } from 'node:stream';

// Deliver the same Maven artifact used by the managed preview, never runtime files.
export const dynamic = 'force-dynamic';
export const runtime = 'nodejs';

export async function GET() {
  const path = join(homedir(), '.cache', 'campus-b', 'app.jar');
  const file = await stat(path);
  const stream = Readable.toWeb(createReadStream(path)) as ReadableStream<Uint8Array>;
  return new Response(stream, {
    headers: {
      'Content-Type': 'application/java-archive',
      'Content-Disposition': 'attachment; filename="campus-lost-found.jar"',
      'Content-Length': String(file.size),
      'X-Content-Type-Options': 'nosniff',
      'Cache-Control': 'no-cache',
    },
  });
}
