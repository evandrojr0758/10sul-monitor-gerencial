const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "content-type, x-monitor-password",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Content-Type": "application/json; charset=utf-8",
};
const ALLOWED = new Set(["monitor_atendimentos", "monitor_asn"]);
const UNIT = "ARA";

function reply(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: CORS });
}

Deno.serve(async (request: Request) => {
  if (request.method === "OPTIONS") return new Response("ok", { headers: CORS });
  const expectedPassword = Deno.env.get("MONITOR_MOBILE_PASSWORD") || "";
  const suppliedPassword = request.headers.get("x-monitor-password") || "";
  if (!expectedPassword) return reply({ error: "A senha do aplicativo ainda não foi configurada no servidor." }, 503);
  if (suppliedPassword.length > 256 || suppliedPassword !== expectedPassword) return reply({ error: "Senha inválida." }, 401);
  const url = Deno.env.get("SUPABASE_URL");
  const secrets = Deno.env.get("SUPABASE_SECRET_KEYS");
  if (!url || !secrets) return reply({ error: "Configuração do servidor incompleta." }, 500);
  let secretKey: string;
  try { secretKey = JSON.parse(secrets).default; }
  catch { return reply({ error: "Chave de servidor indisponível." }, 500); }

  const headers = { apikey: secretKey, Authorization: `Bearer ${secretKey}` };
  try {
    if (request.method === "GET") {
      const params = new URL(request.url).searchParams;
      if (params.get("op") !== "snapshot") return reply({ error: "Operação inválida." }, 400);
      const table = params.get("table") || "";
      if (!ALLOWED.has(table)) return reply({ error: "Tabela inválida." }, 400);
      const offset = Math.max(0, Math.min(100000, Number(params.get("offset") || 0)));
      const limit = Math.max(1, Math.min(500, Number(params.get("limit") || 500)));
      const order = table === "monitor_atendimentos" ? "id.asc" : "os_id.asc,frota.asc";
      const query = new URLSearchParams({ select: "*", unidade: `eq.${UNIT}`, order, offset: String(offset), limit: String(limit) });
      const response = await fetch(`${url}/rest/v1/${table}?${query}`, { headers });
      const body = await response.text();
      if (!response.ok) return reply({ error: "Falha ao ler o histórico.", status: response.status }, 502);
      const rows = JSON.parse(body);
      return reply({ rows, has_more: rows.length === limit });
    }

    if (request.method !== "POST") return reply({ error: "Método não permitido." }, 405);
    const contentLength = Number(request.headers.get("content-length") || 0);
    if (contentLength > 5_000_000) return reply({ error: "Cursor de sincronização muito grande." }, 413);
    const body = await request.json();
    if (body.op === "check") return reply({ ok: true });
    if (body.op !== "delta" || !ALLOWED.has(body.table)) return reply({ error: "Operação ou tabela inválida." }, 400);
    if (!body.known || typeof body.known !== "object" || Array.isArray(body.known)) return reply({ error: "Cursor inválido." }, 400);
    if (!Array.isArray(body.open_ids) || body.open_ids.length > 2000) return reply({ error: "Lista de OS abertas inválida." }, 400);
    const response = await fetch(`${url}/rest/v1/rpc/monitor_web_delta`, {
      method: "POST",
      headers: { ...headers, "Content-Type": "application/json" },
      body: JSON.stringify({
        p_table: body.table,
        p_since: "2026-01-01",
        p_known: body.known,
        p_open_ids: body.open_ids.map(String),
      }),
    });
    if (!response.ok) return reply({ error: "Falha ao buscar as alterações do Monitor." }, 502);
    return reply(await response.json());
  } catch {
    return reply({ error: "Não foi possível concluir a sincronização." }, 500);
  }
});
