import type { NextConfig } from "next";
import { PHASE_PRODUCTION_BUILD, PHASE_DEVELOPMENT_SERVER } from "next/constants";
import { execFileSync } from "node:child_process";

// Only the managed preview needs a host adapter. Package the real Spring application
// before it is started so the health probe never has to wait for dependency downloads.
export default function configure(phase: string): NextConfig {
  if (phase === PHASE_PRODUCTION_BUILD || phase === PHASE_DEVELOPMENT_SERVER) {
    execFileSync("bash", ["preview/prepare.sh"], { stdio: "inherit", timeout: 540000 });
    // The managed probe has a short deadline; wait for MySQL and Spring during preparation.
    execFileSync("bash", ["preview/start.sh"], { stdio: "inherit", timeout: 90000 });
  }
  return { poweredByHeader: false };
}
