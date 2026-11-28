const origin = "https://biblioteca-web-api.onrender.com";

export async function onRequest({ request, env }) {
  const incoming = new URL(request.url);
  const method = request.method;
  const headers = new Headers({ Accept: "application/json" });
  // Solo la sesión de Tomcat debe llegar a Render.
  const session = (request.headers.get("Cookie") || "").match(/(?:^|;\s*)JSESSIONID=([\w.-]+)/);
  if (session) headers.set("Cookie", "JSESSIONID=" + session[1]);
  if (method !== "GET") {
    if (request.headers.get("Origin") !== incoming.origin || request.headers.get("X-Biblioteca") !== "web") {
      return Response.json({ error: "Origen no autorizado." }, { status: 403 });
    }
    headers.set("Content-Type", request.headers.get("Content-Type") || "");
    headers.set("X-Biblioteca", "web");
  }
  if (!/^\/biblioteca-backend\/portal\/[a-z]+(?:\/[a-z]+)*$/.test(incoming.pathname)) {
    return Response.json({ error: "Ruta no encontrada." }, { status: 404 });
  }
  try {
    const local = ["127.0.0.1", "localhost"].includes(incoming.hostname)
    const target = local && env.LOCAL_API_ORIGIN ? env.LOCAL_API_ORIGIN : origin
    const upstream = await fetch(target + incoming.pathname + incoming.search, {
      method, headers, body: method === "GET" || method === "HEAD" ? undefined : request.body,
      redirect: "manual", cache: "no-store"
    });
    const outgoing = new Headers({ "Cache-Control": "no-store", "Content-Type": "application/json; charset=utf-8" });
    const cookie = upstream.headers.get("Set-Cookie")?.match(/(?:^|,\s*)JSESSIONID=([\w.-]+)/);
    if (cookie) outgoing.set("Set-Cookie", "JSESSIONID=" + cookie[1] + "; Path=/biblioteca-backend/portal; HttpOnly; Secure; SameSite=Lax");
    if (method === "DELETE" && incoming.pathname.endsWith("/sesion") && upstream.ok) {
      outgoing.set("Set-Cookie", "JSESSIONID=; Path=/biblioteca-backend/portal; Max-Age=0; HttpOnly; Secure; SameSite=Lax");
    }
    if (upstream.status !== 204 && !upstream.headers.get("Content-Type")?.includes("application/json")) {
      const status = upstream.ok || upstream.status < 400 ? 502 : upstream.status;
      return Response.json({ error: "Render no devolvió una respuesta de la API." }, { status, headers: outgoing });
    }
    return new Response(upstream.body, { status: upstream.status, headers: outgoing });
  } catch {
    return Response.json({ error: "No se pudo contactar con Render." }, { status: 502, headers: { "Cache-Control": "no-store" } });
  }
}
