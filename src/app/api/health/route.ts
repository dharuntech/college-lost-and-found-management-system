import { db } from "@/db";
import { sql } from "drizzle-orm";
import { campusFetch } from "@/preview";

export const dynamic = "force-dynamic";

export async function GET() {
  try {
    const [app] = await Promise.all([campusFetch("/api/health"), db.execute(sql`select 1`)]);
    if (app.ok) return Response.json(await app.json());
  } catch {
    // Do not expose process or database information through this endpoint.
  }
  return Response.json({ ok: false }, { status: 503 });
}
