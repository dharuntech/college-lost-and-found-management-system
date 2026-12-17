/** Managed preview transport. All HTML, API authorization, media and data are served by Spring. */
import { campusFetch } from "@/preview";
import type { NextRequest } from "next/server";

export const dynamic = "force-dynamic";
export const runtime = "nodejs";

async function serve(request: NextRequest) {
  const { pathname, search } = request.nextUrl;
  if (
    pathname !== "/" &&
    !/^\/(?:[a-z-]+\.html|admin\/[a-z-]+\.html|assets\/[a-z0-9_./-]+|api\/(?:public|admin|media)\/[a-z0-9_./-]+)$/i.test(
      pathname
    )
  ) {
    return new Response("Not found", { status: 404 });
  }
  const headers = new Headers();
  for (const field of ["content-type", "accept", "sec-fetch-site", "x-xsrf-token", "origin"]) {
    const value = request.headers.get(field);
    if (value) headers.set(field, value);
  }
  const cookies = request.cookies
    .getAll()
    .filter(({ name }) => name === "lf_admin_session" || name === "XSRF-TOKEN");
  if (cookies.length)
    headers.set(
      "cookie",
      cookies.map(({ name, value }) => `${name}=${encodeURIComponent(value)}`).join("; ")
    );
  const init: RequestInit & { duplex?: "half" } = { headers, method: request.method, redirect: "manual" };
  if (!["GET", "HEAD"].includes(request.method) && request.body) {
    init.body = request.body;
    init.duplex = "half";
  }
  try {
    const upstream = await campusFetch(pathname + search, init);
    const responseHeaders = new Headers();
    for (const field of [
      "content-type",
      "cache-control",
      "content-disposition",
      "content-security-policy",
      "location",
      "x-content-type-options",
      "pragma",
      "expires",
    ]) {
      const value = upstream.headers.get(field);
      if (value) responseHeaders.set(field, value);
    }
    const embeddedTls =
      request.nextUrl.protocol === "https:" ||
      request.headers.get("x-forwarded-proto")?.split(",")[0] === "https" ||
      request.headers.get("host")?.endsWith(".e2b.app");
    // The platform embeds previews. Restrict its HTTPS cookies to the top-level site's partition.
    for (const value of upstream.headers.getSetCookie()) {
      const cookie = embeddedTls
        ? value.replace(/; SameSite=Lax/i, "; Secure; SameSite=None; Partitioned")
        : value;
      responseHeaders.append("Set-Cookie", cookie);
    }
    return new Response(upstream.body, { status: upstream.status, headers: responseHeaders });
  } catch {
    return Response.json(
      { error: "The campus service is starting. Please try again shortly." },
      { status: 503 }
    );
  }
}

export { serve as GET, serve as HEAD, serve as POST, serve as PUT, serve as DELETE };
