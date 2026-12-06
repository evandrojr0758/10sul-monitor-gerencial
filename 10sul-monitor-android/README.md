# 10 Sul Monitor — Android offline

Aplicativo de consulta, sem edição de ordens. A interface e os dados ficam no aparelho; a internet só é usada para a carga inicial e para sincronizar alterações. O acesso à sincronização pede somente uma senha.

## Recursos

- Histórico local das manutenções ARA.
- Primeira carga paginada de `monitor_atendimentos` e `monitor_asn`.
- Atualizações incrementais pelo RPC existente `monitor_web_delta`.
- Pesquisa por frota/OS, filtro de evento, resumo da oficina e detalhes.
- Consulta do último cache quando o celular estiver sem internet.
- Função Supabase que limita o acesso do app às tabelas do Monitor; nenhuma chave de banco é incluída no APK.

## Build

Abra `android/` no Android Studio com Android SDK 35 e JDK 17 ou superior. O build gera um APK debug instalável. Este ambiente de trabalho não tem Android SDK nem Gradle, então não foi possível compilar o APK aqui.

Antes de sincronizar, publique `monitor-mobile-sync` no projeto Supabase e configure o segredo `MONITOR_MOBILE_PASSWORD` nas Edge Function Secrets. A senha é validada no servidor por HTTPS; ela não fica gravada no APK nem persiste no aparelho. A chave administrativa fica no servidor e não é enviada ao APK.

Distribua a senha apenas à equipe autorizada. Sem a configuração de `MONITOR_MOBILE_PASSWORD`, o APK abre e permite consultar o cache local, mas não sincroniza.

## Armazenamento

O histórico fica em IndexedDB no armazenamento interno do aplicativo. O aplicativo não envia alterações nem cria ordens de serviço.
