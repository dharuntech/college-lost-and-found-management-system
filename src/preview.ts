// Platform adapter only. The portable application starts with java -jar, without this host.
import { execFile } from "node:child_process";
import { promisify } from "node:util";

const base = "http://127.0.0.1:18087";
const launch = promisify(execFile);
const host = globalThis as typeof globalThis & { campusReady?: Promise<void> };

function ensureReady() {
  return (host.campusReady ??= launch("bash", ["preview/start.sh"], { timeout: 540000 })
    .then(() => undefined)
    .catch((error) => {
      delete host.campusReady;
      console.error("Java preview startup failed:", error.message);
      throw error;
    }));
}

export async function campusFetch(path: string, config: RequestInit = {}) {
  await ensureReady();
  try {
    const response = await fetch(base + path, { ...config, cache: "no-store" });
    if (path === "/api/health" && !response.ok) delete host.campusReady;
    return response;
  } catch (error) {
    // Only a subsequent request will restart the service; never retry a mutation here.
    delete host.campusReady;
    throw error;
  }
}
