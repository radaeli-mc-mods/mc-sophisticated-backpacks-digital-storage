# Plano — Diagnóstico de Conexão na GUI + Alerta de Transição de Sinal (`CONNECTION_DIAGNOSTICS`)

> **Tema:** [Qualidade de Vida (QoL) & Fluxo](../QOL.md) · **Estado:** Implementada (v1 — F1a + F1b) — aguardando validação in-game.
> Documento de design revisado em 2026-12-16 a partir do código da `0.11.0-beta.1` (branch `main`) nos três targets e em `common`. O texto abaixo é o plano; o andamento está em [Fases](#fases). A versão anterior deste arquivo era um rascunho; a auditoria abaixo corrige três premissas dele.

## Objetivo

O jogador abre a aba de qualquer upgrade remoto e vê, ao lado do resumo do vínculo, um ponto colorido com o estado real da conexão: conectado, parcial, ou o motivo exato da falha (fora de alcance, sem energia, rede offline, chunk descarregado, bloco removido, sem permissão, mod ausente, rede incompatível). Isso explica por que um upgrade automático "parou", sem abrir chat nem varrer a rede. Numa fase 2 opcional, um aviso único na action bar avisa quando o sinal cai ou volta com a GUI fechada.

Caminho arcade: nenhuma configuração. O ponto aparece sozinho nas 12 abas com vínculo e o tooltip diz o que fazer. A config `[diagnostics]` só esconde o ponto ou liga/desliga o alerta da fase 2.

## Premissas aplicáveis

| Premissa | Como se aplica |
| --- | --- |
| [P01](../../UPGRADES.md#P01) | Três targets (Forge 1.20.1, NeoForge 1.21.1, NeoForge 26.1.2), backends opcionais; SCC só NeoForge. |
| [P02](../../UPGRADES.md#P02) | O destaque verde do item continua indicando vínculo salvo, não disponibilidade. O diagnóstico é a camada que mostra disponibilidade e incompatibilidade de capacidade. |
| [P03](../../UPGRADES.md#P03) | Usa só as checagens nativas que o adaptador já faz. Nada de forçar chunk; Tom's segue player-centric. |
| [P04](../../UPGRADES.md#P04) | Servidor calcula; cliente só exibe. O diagnóstico nunca autoriza operação. |
| [P06](../../UPGRADES.md#P06) | **Exige nova exceção S2C** (ver achado A2 e decisão D3). |
| [P07](../../UPGRADES.md#P07) | Sem asset novo na recomendação (ponto programático igual ao do Terminal); traduções EN-US e PT-BR. |
| [P09](../../UPGRADES.md#P09) | Reserva/entrega pendente vira estado `QUARANTINED` (mesma regra de `canChangeBinding`). |
| [P11](../../UPGRADES.md#P11) | Só a aba aberta é avaliada, a cada 20 ticks; nada de enumerar a rede, guardar `StorageTarget` ou mandar chat. |
| [P12](../../UPGRADES.md#P12) | JUnit em `common`, testes por target, GameTests e roteiro em jogo SP + servidor dedicado. |
| P05, P08, P10 | Não se aplicam: nenhuma prioridade, transferência ou ciclo muda. |

## O que já existe hoje

Tudo abaixo foi aberto e conferido nos três targets (`targets/<versão>/<loader>/src/main/java/com/radaeli/sophisticatedbackpacksdigitalstoragesexpansion/`), salvo indicação.

- **`storage/StorageConnection`** (idêntico nos três): `record StorageConnection(Status status, Optional<StorageTarget> target)`, `Status` = `CONNECTED`, `NOT_LINKED`, `BACKEND_MISSING`, `DIMENSION_UNAVAILABLE`, `ENDPOINT_UNLOADED`, `ENDPOINT_MISSING`, `ACCESS_DENIED`, `UNAVAILABLE`, cada um com `messageKey` `message.<ns>.<key>` já traduzida.
- **`storage/FluidStorageConnection.Status`**: os mesmos + `UNSUPPORTED_FLUIDS`. **`storage/EnergyStorageConnection.Status`**: os mesmos + `UNSUPPORTED_ENERGY`. Sem chaves de mensagem.
- **`storage/StorageAdapterRegistry.connect(player, endpoint, source, operation[, binding])`**, ordem fixa de guardas: adaptador nulo → `BACKEND_MISSING`; `server.getLevel(dim)` nulo → `DIMENSION_UNAVAILABLE`; `!level.isLoaded(pos)` → `ENDPOINT_UNLOADED` (sem carregar chunk); `!level.mayInteract(player, pos)` → `ACCESS_DENIED`; `adapter.resolve` vazio → `ENDPOINT_MISSING`; `canAccess`/`canBind` falso → **`UNAVAILABLE`**. `FluidStorageAdapterRegistry.connect(..., FluidStorageAccess)` e `EnergyStorageAdapterRegistry.connect(...)` seguem o mesmo molde e devolvem `UNSUPPORTED_*` para backend sem a capacidade (Tom's).
- **`storage/StorageTarget`**: `isReachable(player, source)`, `canAccess(player, source, StorageOperation)` (default = `isReachable`), `canBind`. `FluidStorageTarget.isReachable(player, source, FluidStorageAccess)` e `EnergyStorageTarget.isReachable(player, source)` são interfaces separadas.
- **Checagens nativas por adaptador** (todas booleanas hoje):
  - AE2: dimensão da fonte ≠ endpoint; `accessPoint.isActive()`; nó acionável nulo/inativo; `grid.getEnergyService().isNetworkPowered()`; `distanceToSqr <= accessPoint.getRange()²`.
  - RS2 (1.21.1/26.1.2): rede nula ou sem `StorageNetworkComponent`; `PlatformSecurityNetworkComponent.isAllowed(BuiltinPermission.INSERT/EXTRACT, player)`; validadores `NetworkItemPlayerValidator.isValid(PlayerCoordinates)` do `GraphNetworkComponent`. RS1 (Forge): `network()` nulo; `getSecurityManager().hasPermission(Permission.INSERT/EXTRACT)`; laço nos `IWirelessTransmitter` ativos, mesma dimensão, `distToCenterSqr < range²`.
  - Tom's: `level.isLoaded(pos) && terminal.canInteractWith(player, false)` (Forge: `allowed(player)`). Um único booleano.
  - SCC (`SccAccessPolicy.resolve`, NeoForge): jogador inválido/FakePlayer; antena ausente; `SccCoverage.inRange(dimensional, sameDim, infinite, distSq, range)`; `SccNetwork.at(...)` `!online() || !connected`; `SccSecurity.may(PUT/TAKE)`.
  - Integrated Dynamics (`IntegratedDynamicsAccessPolicy.resolve`): rede via `NetworkHelpers.getNetwork(...)` filtrada por `IntegratedDynamicsLinkDiscovery::online`, elemento + `eligible` (Omni habilitado/grupo); sem raio; `canAccess` exige rede `IngredientComponent.ITEMSTACK`. Itera `network.getElements()` a cada chamada.
- **Pendências de custódia:** `ManuallyLinkedUpgrade.canChangeBinding(stack)` = `!ItemDeliveryJournal.hasPending(stack)`, sobrescrito em `RemotePumpUpgradeItem` (`PumpReservation`), `RemoteXpPumpUpgradeItem` (`XpFluidReservation`), `RemoteFeedingUpgradeItem` (`FeedingReservation`) e `RemoteAlchemyUpgradeItem` (`AlchemyReservation`). Chave existente: `message.<ns>.pending_reservation`.
- **Containers:** 11 containers estendem `upgrade/LinkedStorageUpgradeContainer` (direto ou via `PriorityLinkedStorageUpgradeContainer`): Deposit, Restock, Pickup, Magnet, Refill, Feeding, Alchemy, Pump, XP Pump, Battery e Terminal. `RemoteCraftingUpgradeContainer` estende `CraftingUpgradeContainer` e `RemoteAutoSmeltingUpgradeContainer` estende `AutoCookingUpgradeContainer`, ambos nativos, com `getEndpoint()` próprio.
- **Aba aberta no servidor (Sophisticated Core, conferido por `javap` nos jars 1.5.10.2402, 1.5.1.2341 e 1.5.34.2469):** `StorageContainerMenuBase.getOpenContainer()` lê `IStorageWrapper.getOpenTabId()`; o cliente já envia `openTabId` pelo canal nativo e o servidor aplica em `handlePacket`/`handleMessage` → `setOpenTabId`. Ou seja, **o servidor já sabe qual aba está aberta**, sem pacote novo.
- **Canal nativo só C2S:** `UpgradeContainerBase.sendDataToServer` → `SyncContainerClientDataPayload` (Forge: `SyncContainerClientDataMessage`), registrado `playToServer` / `PLAY_TO_SERVER` nos três cores. Não há caminho S2C genérico para containers de upgrade.
- **Molde S2C existente:** `upgrade/RemoteTerminalSyncPayload` — NeoForge `event.registrar("1").playToClient(TYPE, CODEC, ...)` (1.21.1 `ResourceLocation`, 26.1.2 `Identifier`); Forge `NetworkRegistry.newSimpleChannel(<ns>:remote_terminal_sync, PROTOCOL "1")` + `RemoteTerminalClientHandler` (cliente isolado). O handler valida `containerMenu instanceof StorageContainerMenuBase`, `containerId == menu` e o tipo do container no índice. `RemoteTerminalUpgradeContainer.onPlayerTick` (`PlayerTickEvent.Post` / `TickEvent.Phase.END`) percorre os containers do menu e só envia em mudança (`sentStatus`, `sentFlags`). 26.1.2 tem também `CraftingCatalogPayload`.
- **Rótulo de conexão:** `client/LinkedStorageUpgradeTab.connectionLabel(Position, Supplier<Optional<StorageEndpoint>>)` cria o `ConnectionLabel` privado, `Dimension(86, 10)`, `Label` nativo com largura máxima 86 (o `Label` do Core trunca sozinho com `getTruncatedText`, confirmado nos três cores) e tooltip `StorageText.endpoint(...)` ou `item.<ns>.linked_upgrade.hint`. É usado por 12 abas; o Terminal não tem rótulo, tem o rodapé do `RemoteTerminalPanel`.
- **Ponto de status do Terminal:** `RemoteTerminalPanel` desenha um ponto 5×5 de cantos cortados (anel `DOT_OUTLINE 0xFF373737`, miolo 3×3) com `DOT_ONLINE 0xFF4FAE3F`, `DOT_PENDING 0xFFD9A227` (valor anterior à revisão visual; hoje `0xFFF5CB4B`), `DOT_OFFLINE 0xFFC8433A`, `DOT_NONE 0xFF8B8B8B`; geometria em `common/.../terminal/TerminalLayout` (`STATUS_DOT = 5`, `STATUS_DOT_GAP = 3`).
- **Config cliente:** `config/CraftingClientConfig` (`ModConfigSpec`/`ForgeConfigSpec`, seção `[crafting]`) registrada como `ModConfig.Type.CLIENT` nos três targets → arquivo `sophisticated_backpacks_digital_storages_expansion-client.toml`. `RemoteBatteryConfig` é a config `SERVER`.
- **Traduções:** `en_us.json` e `pt_br.json` em `targets/1.21.1/neoforge/.../lang/` (o Forge reaproveita os recursos do 1.21.1 no build) e em `targets/26.1.2/neoforge/.../lang/`.

### Achados da auditoria (corrigem o rascunho)

- **A1 — `StorageConnection` não distingue sem energia / fora de alcance / outra dimensão.** Todos os adaptadores colapsam essas causas num booleano e o registro devolve `UNAVAILABLE` ("offline ou fora de alcance"). Precisamos de um contrato novo por alvo (`diagnose`, seção 3).
- **A2 — Não existe sincronização "pelo próprio container" no sentido servidor → cliente.** O canal do Sophisticated só leva C2S nos três cores. Até o badge da v1 precisa de um payload S2C novo (nova exceção P06) ou de um `DataSlot` por Mixin. O rascunho dizia "zero networking na v1"; isso não é possível.
- **A3 — O servidor já conhece a aba aberta** (`getOpenContainer()`), então a v1 não precisa de pacote C2S novo nem de "sessão" como a do Terminal.
- **A4 — Tom's só tem resultado genérico;** Integrated Dynamics não tem raio. A matriz por backend abaixo substitui a do rascunho, que dizia "Completo" para todos.
- **A5 — Um widget serve 12 abas.** Embutir o ponto dentro do `ConnectionLabel`, mantendo o footprint 86×10, cobre todas as abas sem nova âncora e sem tocar em `FilterSlotGrid` ou botões.
- **A6 — São 13 upgrades,** não "9+": 12 com `ConnectionLabel` + Terminal.

## Escopo técnico

### 1. Blocos, itens, entidades

Nenhum. Nenhuma receita, item ou modelo muda.

### 2. Estado e dados

Nada é persistido. Saves não mudam (sem migração).

**Novo em `common` (pacote `...expansion.diagnostics`, Java 17, sem tipos do Minecraft):**

`ConnectionHealthState` — enum com id de rede **fixo** (não usar `ordinal()` no fio):

| Id | Estado | Severidade | Origem |
| --- | --- | --- | --- |
| 0 | `UNLINKED` | `NONE` | endpoint vazio (o cliente deduz sozinho) |
| 1 | `CONNECTED` | `OK` | todas as operações exigidas acessíveis |
| 2 | `PARTIAL` | `WARN` | parte das operações exigidas acessível (flags dizem qual) |
| 3 | `QUARANTINED` | `WARN` | conectado, mas `canChangeBinding(stack) == false` |
| 4 | `OUT_OF_RANGE` | `ERROR` | `ReachFailure.OUT_OF_RANGE` |
| 5 | `WRONG_DIMENSION` | `ERROR` | `ReachFailure.WRONG_DIMENSION` |
| 6 | `NO_POWER` | `ERROR` | `ReachFailure.NO_POWER` |
| 7 | `NETWORK_OFFLINE` | `ERROR` | `ReachFailure.NETWORK_OFFLINE` |
| 8 | `CHUNK_UNLOADED` | `ERROR` | `ENDPOINT_UNLOADED` |
| 9 | `DIMENSION_UNAVAILABLE` | `ERROR` | `DIMENSION_UNAVAILABLE` |
| 10 | `ENDPOINT_MISSING` | `ERROR` | `ENDPOINT_MISSING` |
| 11 | `ACCESS_DENIED` | `ERROR` | `ACCESS_DENIED` ou `ReachFailure.ACCESS_DENIED` |
| 12 | `BACKEND_MISSING` | `ERROR` | `BACKEND_MISSING` |
| 13 | `INCOMPATIBLE` | `ERROR` | `UNSUPPORTED_FLUIDS`, `UNSUPPORTED_ENERGY` ou `ReachFailure.INCOMPATIBLE` |
| 14 | `UNREACHABLE` | `ERROR` | `ReachFailure.UNKNOWN` (Tom's, adaptador sem diagnóstico) |

- `fromId(int)`: id fora da faixa → `UNREACHABLE` (falha explícita, nunca "conectado").
- Estado só do cliente, fora do enum de rede: `CHECKING` (aba aberta, vinculada, sem payload ainda), severidade `NONE`.
- `ConnectionHealthState.Severity` = `NONE`, `OK`, `WARN`, `ERROR`.

`ReachFailure` — enum: `NONE`, `WRONG_DIMENSION`, `OUT_OF_RANGE`, `NO_POWER`, `NETWORK_OFFLINE`, `ACCESS_DENIED`, `INCOMPATIBLE`, `UNKNOWN`.

`ConnectionHealthResolver` — função pura: `resolve(List<OperationCheck> checks, boolean pending) → Result(state, flags)`, com `OperationCheck(Op op, ConnectionHealthState failureOrConnected)` e `Op` = `INSERT`, `EXTRACT`, `ACCESS` (energia, sem direção). Flags (byte): `FLAG_PENDING = 1`, `FLAG_DISABLED = 2`, `FLAG_INSERT_OK = 4`, `FLAG_EXTRACT_OK = 8`.

`ConnectionStatusPalette` — as cinco cores do ponto do Terminal (valores acima) movidas para `common`; `RemoteTerminalPanel` passa a ler daqui. Só `PENDING`/`WARN` mudou, para `0xFFF5CB4B` (R1); o anel `#373737` é obrigatório.

`ConnectionBadgeLayout` — layout puro do ponto dentro do rótulo (seção 5).

`SignalTransitionTracker` (fase 2) — máquina de estados pura por chave de endpoint (seção 3).

**Novo por target:**

- `diagnostics/ConnectionDiagnosticsSource` — interface implementada pelos 11 containers `LinkedStorageUpgradeContainer` (na base), `RemoteCraftingUpgradeContainer` e `RemoteAutoSmeltingUpgradeContainer`: `requiredChecks()` (tabela da seção 3), `getEndpoint()`, `upgradeStack()`, `isUpgradeEnabled()`; lado cliente `clientDiagnostics()`/`receiveDiagnostics(state, flags)`; lado servidor campos transitórios `lastSentState`, `lastSentFlags`, `countdown` (como `sentStatus`/`sentFlags` do Terminal).
- `diagnostics/ConnectionDiagnosticsService` — avaliação no servidor (seção 3).
- `diagnostics/ConnectionDiagnosticsPayload` — S2C (seção 4).
- `StorageTarget.diagnose(...)` e `StorageAdapterRegistry.diagnose(...)` (seção 3).

### 3. Regras e cálculos

**3.1 Contrato `diagnose` (novo, por target).**

- `StorageTarget.diagnose(ServerPlayer player, SourceLocation source, StorageOperation operation): ReachFailure`. Default: `canAccess(...) ? NONE : UNKNOWN`.
- **Invariante obrigatória:** `diagnose(...) == NONE` ⇔ `canAccess(...) == true`. Para AE2, RS, SCC e ID, `isReachable`/`canAccess` passam a ser derivados de `diagnose` (uma única cadeia de checagens), para que exibição e autoridade nunca divirjam. Tom's fica no default.
- `StorageAdapterRegistry.diagnose(player, endpoint, source, operation): StorageDiagnosis(StorageConnection.Status status, ReachFailure reach)`. `connect` e `diagnose` compartilham um único método privado de guardas, na mesma ordem de hoje; só o último passo muda (booleano vs. `ReachFailure`).
- Fluido e energia: rodar `FluidStorageAdapterRegistry.connect` / `EnergyStorageAdapterRegistry.connect` como hoje. `UNSUPPORTED_*` → `INCOMPATIBLE`; `UNAVAILABLE` → pedir o motivo a `StorageAdapterRegistry.diagnose` do mesmo endpoint (as condições de rede — dimensão, energia, alcance, online — são as mesmas do alvo de itens). Se o alvo de itens disser `NONE` ou `INCOMPATIBLE` (ex.: rede ID só de fluidos), cair em `UNREACHABLE`.

**3.2 Matriz por backend (o que `diagnose` consegue distinguir).**

| Backend | Outra dimensão | Fora de alcance | Sem energia | Rede offline | Permissão da rede | Incompatível | Base no código atual |
| --- | --- | --- | --- | --- | --- | --- | --- |
| AE2 | ✓ | ✓ | ✓ | ✓ | — | — | dimensão; `isActive()`/nó inativo → `NETWORK_OFFLINE` ("offline ou sem canal"); `isNetworkPowered()`; `getRange()` |
| RS2 (1.21.1/26.1.2) | — | ✓ | — | ✓ | ✓ | — | validador do jogador (alcance e dimensão juntos → `OUT_OF_RANGE`); rede nula → `NETWORK_OFFLINE`; `isAllowed` |
| RS1 (Forge) | ✓ | ✓ | — | ✓ | ✓ | — | transmissores ativos só em outra dimensão → `WRONG_DIMENSION`; na dimensão e fora do raio, ou nenhum ativo → `OUT_OF_RANGE`; `network()` nulo; `hasPermission` |
| Tom's | — | — | — | — | — | ✓ | só `UNKNOWN` → `UNREACHABLE`; fluidos/energia → `UNSUPPORTED_*` |
| SCC (NeoForge) | ✓ | ✓ | — | ✓ | ✓ | — | `SccCoverage.inRange` (sem `dimensional` e outra dimensão → `WRONG_DIMENSION`); `!online()‖!connected`; `SccSecurity.may` |
| Integrated Dynamics | — | — | — | ✓ | — | ✓ | sem rede online ou elemento inelegível (Omni desativado/grupo) → `NETWORK_OFFLINE`; sem `ITEMSTACK` → `INCOMPATIBLE` |

Guardas comuns a todos (registro): `BACKEND_MISSING`, `DIMENSION_UNAVAILABLE`, `CHUNK_UNLOADED`, `ACCESS_DENIED` (`mayInteract`), `ENDPOINT_MISSING`.

**3.3 Operações exigidas por upgrade** (`requiredChecks()`):

| Upgrade | Checagens | Observação |
| --- | --- | --- |
| Deposit, Pickup, Magnet | itens `INSERT` | |
| Restock, Refill, Feeding, Alchemy, Crafting | itens `EXTRACT` | |
| Auto-Smelting | itens `EXTRACT` + `INSERT` | `RemoteAutoSmeltingService` usa as duas |
| Terminal | itens `EXTRACT` + `INSERT` | mesmas flags do `refresh()` |
| Pump | fluido `INSERT` se `wrapper.isInput()`, senão `EXTRACT` | mesma escolha de `PumpService` |
| XP Pump | fluido `INSERT` + `EXTRACT` | |
| Battery | energia `ACCESS` | `EnergyStorageAdapterRegistry.connect` |

**3.4 Resolução do estado** (`ConnectionHealthResolver`, pura):

1. Endpoint vazio → `UNLINKED` (sem nenhuma chamada).
2. Cada checagem vira `CONNECTED` ou um estado de erro pela tabela da seção 2.
3. Todas falham → estado da **primeira** checagem da tabela 3.3 (ordem determinística).
4. Parte passa → `PARTIAL` + `FLAG_INSERT_OK`/`FLAG_EXTRACT_OK`.
5. Todas passam e `canChangeBinding(stack) == false` → `QUARANTINED`. Senão `CONNECTED`.
6. `FLAG_PENDING` vai junto em qualquer estado quando há pendência; `FLAG_DISABLED` quando o upgrade está desligado (o diagnóstico roda mesmo assim — ver D5).

Erro vence `QUARANTINED` porque recuperar a pendência exige a rede de volta; a pendência continua no tooltip pela flag.

**3.5 Frequência e custo (P11).**

- Gatilho: `PlayerTickEvent.Post` (NeoForge) / `TickEvent.PlayerTickEvent` fase `END` (Forge), um listener novo ao lado do do Terminal.
- Por tick, com GUI fechada ou aba sem vínculo: um `instanceof StorageContainerMenuBase` e um `getOpenContainer()`. Nada mais.
- Com uma aba `ConnectionDiagnosticsSource` aberta: avalia **no tick seguinte** à troca de aba ou de menu e depois **a cada 20 ticks** (1 s). Cada avaliação faz 1 ou 2 checagens (tabela 3.3), cada uma com o custo de um `connect` atual: `isLoaded`, `getBlockEntity`, comparação de distância, checagem de segurança. Nenhum inventário é enumerado.
- Só a aba aberta do jogador é avaliada (uma por jogador), então não há o que deduplicar dentro da GUI. Nenhum `StorageTarget` é guardado entre avaliações; o único estado é `lastSentState`/`lastSentFlags`/`countdown` no container do servidor, descartado com o menu.
- O Terminal também é avaliado por este serviço (≤ 2 checagens/s a mais enquanto aberto); o `refresh()` de 10 ticks dele não muda.
- Endpoint em chunk descarregado: para no guarda `isLoaded` → `CHUNK_UNLOADED`. Nunca carrega chunk.

**3.6 Fase 2 — alerta fora da GUI (resumo; detalhar antes de abrir a fase).**

- Monitora só upgrades **automáticos, habilitados e vinculados** em mochilas carregadas pelo jogador (Pickup, Magnet, Refill, Feeding, Alchemy, Pump, XP Pump, Battery, Auto-Smelting).
- A cada **40 ticks**, agrupa por chave `(backendId, dimension, pos, checagens)`: 5 upgrades no mesmo Access Point = 1 avaliação.
- `SignalTransitionTracker`: muda de estado confirmado só após **2 leituras consecutivas** iguais (80 ticks); alerta só em transição `OK/WARN ↔ ERROR` (não entre dois erros); **cooldown de 200 ticks** por chave entre alertas. Mapa por jogador limpo em logout e em parada do servidor; troca de dimensão zera as confirmações.
- Nenhum chat: o servidor manda `SignalTransitionPayload`; o cliente decide exibir conforme a config.

### 4. Rede (servidor ↔ cliente)

**Nova exceção P06 (depende de D3):** um payload S2C efêmero, ligado à aba aberta do menu, no mesmo modelo do Terminal. Consulta, ações e validação continuam no canal nativo.

| Pacote | Direção | Campos | Quando | Limite de taxa | Validação no destino |
| --- | --- | --- | --- | --- | --- |
| `ConnectionDiagnosticsPayload` (id `<ns>:connection_diagnostics`) | S2C | `varInt menu`, `varInt container`, `byte state` (id da seção 2), `byte flags` | abertura/troca da aba (1 envio) e depois só quando `state` ou `flags` mudam | no máximo 1 por 20 ticks por jogador; ≤ 12 bytes | cliente: `containerMenu instanceof StorageContainerMenuBase`, `containerId == menu`, `getUpgradeContainers().get(container) instanceof ConnectionDiagnosticsSource`; senão descarta. Id desconhecido → `UNREACHABLE` |
| `SignalTransitionPayload` (fase 2, id `<ns>:signal_transition`) | S2C | `String backendId`, `byte previous`, `byte state`, `varInt upgradeCount` | transição confirmada | ≤ 1 por chave a cada 200 ticks | cliente: ignora se config `OFF` |

Registro por target:

- **NeoForge 1.21.1:** `event.registrar("1").playToClient(TYPE, CODEC, handler)` com `ResourceLocation.fromNamespaceAndPath`; listener no `modEventBus` como `RemoteTerminalSyncPayload::register`.
- **NeoForge 26.1.2:** igual, com `Identifier.fromNamespaceAndPath`.
- **Forge 1.20.1:** `SimpleChannel` próprio `<ns>:connection_diagnostics`, `PROTOCOL = "1"`, `PacketDistributor.PLAYER`, handler cliente isolado (`ConnectionDiagnosticsClientHandler`, molde `RemoteTerminalClientHandler`). Canal separado para não mexer no protocolo do Terminal.
- Versão: payloads novos nascem em `"1"`; `RemoteTerminalSyncPayload` e `CraftingCatalogPayload` não mudam. O mod já é obrigatório nos dois lados (`side="BOTH"`).
- Nenhum C2S novo na v1 (A3).

Alternativas descartadas (2026-12-16): `DataSlot` via Mixin em `StorageContainerMenuBase` — exige Mixin em construtor de terceiro nos três cores, empacota id do container + estado em 16 bits e quebra com upgrades acima de 15; fica como plano B se D3 for negada. Reaproveitar `RemoteTerminalSyncPayload` — só serve ao Terminal.

### 5. Cliente: telas

- **`ConnectionLabel`** ganha um terceiro supplier (`Supplier<ConnectionDiagnosticsView>`, novo: estado, flags, `synced`). `connectionLabel(...)` ganha a sobrecarga; as 12 abas passam o container. Footprint continua **86×10**.
- **Desenho** (`ConnectionBadgeLayout`, valores relativos ao canto do rótulo):
  - ponto 5×5 em `(0, 1)`, mesma geometria do Terminal (anel `DOT_OUTLINE` de cantos cortados + miolo 3×3);
  - texto em `x + 8` (5 px do ponto + 3 px de folga = `STATUS_DOT + STATUS_DOT_GAP`), largura máxima **78 px**, truncado pelo `Label` nativo;
  - com `showTabStatusBadge = false`: sem ponto, texto em `x`, largura 86 (igual a hoje).
- **Cor do ponto:** `NONE` (inclui `UNLINKED` e `CHECKING`) → `DOT_NONE`; `OK` → `DOT_ONLINE`; `WARN` → `DOT_PENDING`; `ERROR` → `DOT_OFFLINE`.
- **Estado inicial no cliente:** endpoint vazio → `UNLINKED` na hora; vinculado e sem payload → `CHECKING`. `CHECKING` aparece só antes do 1º payload daquele menu: fechar a aba não descarta o estado no cliente, que assim espelha o último envio do servidor. Reaberta depois de ≥ 1 tick fechada, o servidor zera o cache e reenvia em ≤ 1 tick; fechada e reaberta no mesmo tick, o estado já exibido continua válido (opção `(a)`, aprovada pelo CTO em 2026-12-16).
- **Tooltip** (ordem fixa):
  1. linha atual de endpoint (`StorageText.endpoint`) ou dica de vínculo;
  2. título do estado (`gui.<ns>.diagnostics.state.<estado>`): `NONE` cinza, `OK` verde, `WARN` dourado, `ERROR` vermelho (`ChatFormatting`, nunca `DARK_GRAY`; a linha 1 é branca);
  3. dica de ação em cinza (chave da seção 8), quando houver;
  4. `message.<ns>.pending_reservation` em dourado se `FLAG_PENDING`;
  5. `message.<ns>.disabled` em cinza se `FLAG_DISABLED`.
- **Terminal:** não ganha ponto novo. A cor do ponto do rodapé segue a severidade do diagnóstico quando há payload e fica cinza (`NONE`) antes do primeiro envio (R3). Quando o diagnóstico for `ERROR`, `gridMessage()` mostra o título no lugar de `terminal.offline` e a dica logo abaixo, sem linha em branco, mantendo as duas linhas em branco com sombra. O texto é limitado a `floor(altura da grade / 10)` linhas: se título + dica não couberem, aparece só o título e a dica fica no tooltip do rodapé (N1). Com `CONNECTED`/`PARTIAL`, a grade não muda.

### 6. Integrações

Cada backend implementa `diagnose` no seu adaptador existente, dentro do pacote de integração já isolado; nenhum import novo fora deles. Backend ausente continua caindo em `BACKEND_MISSING` pelo registro. SCC só nos dois NeoForge. A tabela 3.2 é o contrato.

### 7. Config

Seção nova `[diagnostics]` **no mesmo spec cliente** de `CraftingClientConfig` (mesmo arquivo `sophisticated_backpacks_digital_storages_expansion-client.toml`; não registrar um segundo spec `CLIENT` com o nome padrão). Um acessor `DiagnosticsClientConfig` (novo) só lê.

| Chave | Tipo | Default | Fase | Motivo |
| --- | --- | --- | --- | --- |
| `showTabStatusBadge` | bool | `true` | 1 | esconder o ponto para quem prefere a aba limpa |
| `signalTransitionAlert` | enum `OFF`, `ACTION_BAR` | conforme D2 (recomendado `ACTION_BAR`) | 2 | alerta fora da GUI |

`HUD_ICON` do rascunho sai: exigiria asset novo (P07) sem pedido explícito.

### 8. Receita, tooltip, lang, tutorial

Sem receita nem tutorial. Chaves novas em `en_us.json` e `pt_br.json` dos dois diretórios de lang (1.21.1 e 26.1.2). Textos provisórios; o Developer pode polir sem mudar a chave.

| Chave (`<ns>` = `sophisticated_backpacks_digital_storages_expansion`) | EN-US | PT-BR |
| --- | --- | --- |
| `gui.<ns>.diagnostics.checking` | Checking connection… | Verificando conexão… |
| `gui.<ns>.diagnostics.state.connected` | Connected | Conectado |
| `gui.<ns>.diagnostics.state.partial_insert` | Partial: can only store | Parcial: só guarda |
| `gui.<ns>.diagnostics.state.partial_extract` | Partial: can only take | Parcial: só retira |
| `gui.<ns>.diagnostics.state.quarantined` | Connected, recovery pending | Conectado, recuperação pendente |
| `gui.<ns>.diagnostics.state.out_of_range` | Out of range | Fora de alcance |
| `gui.<ns>.diagnostics.state.wrong_dimension` | Different dimension | Outra dimensão |
| `gui.<ns>.diagnostics.state.no_power` | Network has no power | Rede sem energia |
| `gui.<ns>.diagnostics.state.network_offline` | Network offline | Rede offline |
| `gui.<ns>.diagnostics.state.chunk_unloaded` | Storage chunk unloaded | Chunk descarregado |
| `gui.<ns>.diagnostics.state.dimension_unavailable` | Dimension unavailable | Dimensão indisponível |
| `gui.<ns>.diagnostics.state.endpoint_missing` | Storage block missing | Bloco ausente |
| `gui.<ns>.diagnostics.state.access_denied` | Access denied | Acesso negado |
| `gui.<ns>.diagnostics.state.backend_missing` | Storage mod missing | Mod ausente |
| `gui.<ns>.diagnostics.state.incompatible` | Wrong network type | Rede incompatível |
| `gui.<ns>.diagnostics.state.unreachable` | No connection | Sem conexão |
| `gui.<ns>.diagnostics.hint.out_of_range` | Move closer to the access point. | Aproxime-se do ponto de acesso. |
| `gui.<ns>.diagnostics.hint.wrong_dimension` | Go to the storage's dimension. | Vá para a dimensão do armazenamento. |
| `gui.<ns>.diagnostics.hint.no_power` | Power the network. | Ligue a energia da rede. |
| `gui.<ns>.diagnostics.hint.network_offline` | Check the controller or connector. | Confira controlador ou conector. |
| `gui.<ns>.diagnostics.hint.chunk_unloaded` | Go closer or keep it loaded. | Aproxime-se ou carregue o chunk. |
| `gui.<ns>.diagnostics.hint.dimension_unavailable` | Re-link the upgrade. | Refaça o vínculo. |
| `gui.<ns>.diagnostics.hint.endpoint_missing` | Re-link the upgrade. | Refaça o vínculo. |
| `gui.<ns>.diagnostics.hint.access_denied` | Ask the network owner. | Peça acesso ao dono da rede. |
| `gui.<ns>.diagnostics.hint.backend_missing` | Install it; link kept. | Instale o mod; vínculo mantido. |
| `gui.<ns>.diagnostics.hint.incompatible` | Link a network that supports this. | Use uma rede que aceite isto. |
| `gui.<ns>.diagnostics.hint.unreachable` | Check range, power, access. | Confira alcance, energia e acesso. |
| `message.<ns>.diagnostics.lost` (fase 2) | %1$s: connection lost (%2$s) | %1$s: conexão perdida (%2$s) |
| `message.<ns>.diagnostics.restored` (fase 2) | %1$s: connection restored | %1$s: conexão restabelecida |

Todo estado `ERROR` tem chave `hint.*` própria e curta (revisão visual, N1): as frases longas de `message.*` não cabem na grade 5×N do Terminal. Reaproveitadas sem chave nova: `message.<ns>.pending_reservation` e `.disabled`; `gui.<ns>.not_linked` para `UNLINKED`.

Truncamento em 78 px (N2), no 1.21.1: PT-BR `gui.<ns>.linked` é "Vínculo: %s"; `backend.<ns>.integrateddynamics.short` é "ID" em EN-US e PT-BR (o nome completo segue na linha 1 do tooltip).

## Requisitos visuais (para o Visual Designer)

- **Peça:** um indicador de estado no rótulo de conexão, legível em escala de GUI 1 sobre o fundo nativo da aba, distinguindo 4 severidades sem tooltip.
- **Recomendação (D4):** sem sprite. Reaproveitar o ponto programático do Terminal (mesma linguagem visual já aprovada no rodapé). O Visual Designer confere contraste das quatro cores existentes no fundo da aba e, se precisar, propõe ajuste de valor em `ConnectionStatusPalette` (vale para o Terminal também). Nenhuma variante nova de asset.
- **Se D4 escolher sprite:** faixa `assets/<ns>/textures/gui/connection_status.png`, **20×5 px**, 4 quadros de 5×5 na ordem `NONE`, `OK`, `WARN`, `ERROR`, margem transparente; desenhada no mesmo ponto `(0, 1)` do rótulo. Seguir a paleta e o aro de [UPGRADE_VISUALS.md](../../design/UPGRADE_VISUALS.md) (contorno `#0E1119`, sem logos nem texto).
- **Não** usar as cores das redes (fluix, dourado SCC, carvalho, azul RS, ciano Menril) para severidade: elas identificam backend, não estado.

## Contratos

| Contrato | Valor | Quem usa |
| --- | --- | --- |
| Ids de `ConnectionHealthState` no fio | tabela da seção 2 (0–14), fixos; desconhecido → `UNREACHABLE` | payload, cliente, testes |
| Flags | `PENDING 1`, `DISABLED 2`, `INSERT_OK 4`, `EXTRACT_OK 8` | payload, tooltip, testes |
| Severidade → cor | `NONE` `0xFF8B8B8B`, `OK` `0xFF4FAE3F`, `WARN` `0xFFF5CB4B`, `ERROR` `0xFFC8433A`, anel `0xFF373737` (`ConnectionStatusPalette`) | badge, Terminal, Visual Designer |
| Footprint do rótulo | 86×10, inalterado | 12 abas |
| Ponto | 5×5 em `(0, 1)` do rótulo; texto em `x+8`, largura 78 | `ConnectionBadgeLayout`, renderer |
| Sprite (só se D4 = sprite) | `textures/gui/connection_status.png`, 20×5, 4 quadros | Visual Designer, renderer |
| Âncoras (relativas à aba, sem mudança) | Deposit/Restock/Pickup/Magnet `(25, 109)`; Feeding `(25, controlsY − y + 26)`; Refill `(25, footerY − y + 5)`; Alchemy `(3, footerY − y + 21)`; Pump/XP Pump/Battery `(5, connectionY − y)` (Battery: `StatusLabel` 14 px abaixo, intocado); Auto-Smelting `(5, connection)` com `PendingLabel` 12 px abaixo; Crafting `(25, 144)` ao lado do botão de prioridade `(4, 139)`, acima dos controles manuais `(4, 158)` | Developer, revisor |
| Terminal | sem ponto novo; cor do ponto pela severidade do diagnóstico; `gridMessage()` usa título + dica em `ERROR`, limitado às linhas da grade | `RemoteTerminalPanel` |
| Frequência | avaliação no tick seguinte à troca de aba, depois a cada 20 ticks; envio só em mudança | serviço, GameTests |
| Invariante | `diagnose == NONE` ⇔ `canAccess` | adaptadores, testes |
| Config | `[diagnostics] showTabStatusBadge = true` no `-client.toml` existente | cliente |
| Lang | chaves da seção 8, EN-US + PT-BR, nos dirs 1.21.1 e 26.1.2 | `verify-jar`, revisor |

## Fora de escopo

- Alerta fora da GUI na v1 (fase 2, depende de D1).
- `HUD_ICON` e qualquer asset novo sem pedido explícito.
- Diagnóstico dentro do item (tooltip no inventário, sem aba aberta): exigiria avaliação fora do menu.
- Medir canais AE2, carga de energia, contagem de itens ou qualquer leitura de conteúdo da rede.
- Mudanças em `CHANGELOG.md`, commits e push (fora deste pedido).

## Riscos e decisões em aberto

### Riscos

- **R1 — RS sem energia:** não confirmei se RS2/RS1 sem energia derruba a rede (nulo) ou só desativa componentes. Plano: mapear como `NETWORK_OFFLINE` ("offline") até confirmar; verificar com `RealNetworks` no 26.1.2 e em jogo nos três targets. Se der para distinguir, promover a `NO_POWER` sem mudar o contrato. **Achado (F1b):** no RS2 (26.1.2 e 1.21.1) a rede sem energia continua existindo e os transmissores desligam, então a aba dizia "Fora de alcance"; agora, quando nenhum transmissor valida o jogador e a energia armazenada é zero, a resposta é `NO_POWER`. Com energia armazenada maior que zero e abaixo do consumo, continua `OUT_OF_RANGE`. No RS1 (1.20.1) a rede parada (`!canRun()`) é `NO_POWER` se a energia armazenada não paga um tick de consumo, senão `NETWORK_OFFLINE`.
- **R2 — AE2 nó inativo** mistura falta de canal e falta de energia no nó. O texto de `NETWORK_OFFLINE` cobre os dois; `NO_POWER` só quando `isNetworkPowered()` for falso.
- **R3 — Refatorar `isReachable` para derivar de `diagnose`** mexe no caminho de autoridade. Mitigação: invariante testada por backend e os GameTests de acesso existentes (`AccessGameTests`, `IntegratedAccessGameTests`, fixtures de segurança) sem alteração devem passar.
- **R4 — `openTabId` fica no wrapper.** Numa mochila colocada aberta por dois jogadores, a aba aberta é compartilhada; no pior caso avaliamos uma aba que um deles não está vendo (custo de 1–2 checagens/s). Aceitável; registrar no teste manual.
- **R5 — Forge 1.20.1:** as diferenças de adaptador AE2 (15.x) e RS1 precisam ser conferidas linha a linha na implementação; a matriz 3.2 já separa RS1. **Achado (F1b):** o AE2 15.x usa o mesmo mapeamento do 1.21.1; o RS1 segue a matriz. Regra aprovada pelo CTO em 2026-12-16: no RS1, `WRONG_DIMENSION` só quando há transmissor ativo na rede e nenhum na dimensão do jogador; sem nenhum transmissor ativo, `OUT_OF_RANGE`, como no RS2.
- **R6 — Integrated Dynamics itera os elementos da rede** em cada checagem. A 1 Hz com uma aba aberta é aceitável; medir numa rede grande no teste manual.
- **R7 — Fase 2:** a API para listar mochilas carregadas (inventário/Curios) não foi auditada; fica para o detalhamento da fase 2.

### Decisões aprovadas (2026-12-16)

O usuário aprovou **D1 = a** (só o indicador nas abas e o motivo no Terminal; alerta fora da GUI na F2), **D2 = a** (default `ACTION_BAR` para o alerta da F2, ainda não implementado), **D3 = a** (exceção [P06](../../UPGRADES.md#P06) para `ConnectionDiagnosticsPayload`), **D4 = a** (ponto programático, sem asset novo) e **D5 = a** (upgrade desligado é diagnosticado, com `FLAG_DISABLED`).

As alternativas consideradas:

1. **D1 — Escopo da v1.** (a) Só o indicador nas abas; alerta fora da GUI na fase 2. (b) Os dois juntos. **Recomendação: (a).** O indicador entrega o valor principal com um pacote pequeno e custo só com a aba aberta; o alerta exige monitorar mochilas fechadas, histerese e API ainda não auditada (R7).
2. **D2 — Default do alerta fora da GUI** (se/quando entrar). (a) `ACTION_BAR`. (b) `OFF`. **Recomendação: (a) `ACTION_BAR`.** Com confirmação de 2 leituras, cooldown de 200 ticks e dedup por endpoint, é um aviso raro e fora do chat (P11); desligado ninguém descobre a função.
3. **D3 — Nova exceção P06.** (a) Aprovar `ConnectionDiagnosticsPayload` S2C (≤ 12 bytes, só com a aba aberta, só em mudança), no molde do Terminal. (b) `DataSlot` via Mixin no menu do Sophisticated. **Recomendação: (a).** Não existe caminho S2C nativo (A2); (b) é Mixin em construtor de terceiro nos três cores e tem limite de índice. Sem (a) ou (b), a feature não tem como mostrar estado ao vivo.
4. **D4 — Indicador programático ou sprite.** (a) Ponto programático 5×5 igual ao do Terminal. (b) Sprite novo 20×5. **Recomendação: (a).** Já é a linguagem visual aprovada no rodapé do Terminal, não cria variante de asset (P07) e libera Developer e Visual Designer em paralelo (o designer só revisa contraste).
5. **D5 — Upgrade desligado.** (a) Diagnosticar mesmo assim e acrescentar a linha "desligado" no tooltip. (b) Ponto cinza sem checar. **Recomendação: (a).** O jogador vê se a rede está pronta antes de ligar; o custo é o mesmo (só a aba aberta).

## Critérios de aceite

### Testes unitários — `common` (`:common:test`)

- `ConnectionHealthStateTest`: ids 0–14 estáveis e únicos; `fromId(-1)` e `fromId(15)` → `UNREACHABLE`; severidade de cada estado igual à tabela.
- `ConnectionHealthResolverTest`:
  - lista vazia de checagens com endpoint vazio → `UNLINKED`;
  - uma checagem `CONNECTED` → `CONNECTED`, flags com `INSERT_OK` ou `EXTRACT_OK` corretas;
  - `EXTRACT` ok + `INSERT` `ACCESS_DENIED` → `PARTIAL` com `EXTRACT_OK` e sem `INSERT_OK`;
  - as duas falham com motivos diferentes → motivo da primeira checagem da tabela 3.3;
  - tudo ok + pendência → `QUARANTINED` com `FLAG_PENDING`;
  - erro + pendência → o erro, com `FLAG_PENDING`;
  - desligado → `FLAG_DISABLED` sem mudar o estado.
- `ConnectionBadgeLayoutTest`: ponto em `(0, 1)` 5×5, texto em 8 com largura 78; badge oculto → texto em 0 com largura 86; nada passa de 86×10.
- `SignalTransitionTrackerTest` (fase 2): 1 leitura não confirma; 2 confirmam; oscilação `OK/ERROR/OK/ERROR` a cada leitura não gera alerta; cooldown de 200 ticks; erro → erro diferente não alerta; chaves independentes; `reset` limpa.

### Testes por target (`test`, JUnit)

- `ConnectionDiagnosticsMappingTest` (três targets): todo valor de `StorageConnection.Status`, `FluidStorageConnection.Status` e `EnergyStorageConnection.Status` tem estado definido (falha se surgir valor novo sem mapeamento); `ReachFailure` → estado conforme tabela.
- Codec de `ConnectionDiagnosticsPayload`: ida e volta preserva menu, container, estado e flags.

### GameTests (`runGameTestServer -PbackendProfile=all`; nomes entram no gate de cenários exigidos de cada target)

Classe nova `ConnectionDiagnosticsGameTests` por target, usando as fixtures existentes (`MemoryNetwork` nos três; `IntegratedNetworkFixture` nos três; `RealNetworks`, `RsSecurityFixture`, `SccSecurityFixture` no 26.1.2):

- `diagnosticsUnlinked`, `diagnosticsConnected`, `diagnosticsBackendMissing`, `diagnosticsEndpointMissing` (bloco quebrado), `diagnosticsAccessDenied` (`mayInteract` falso);
- `diagnosticsChunkUnloaded`: endpoint em chunk descarregado → `CHUNK_UNLOADED` **e** o chunk continua descarregado depois da avaliação;
- `diagnosticsPartialInsertOnly` (permissão só de inserção, backend com segurança disponível no target);
- `diagnosticsQuarantined` (entrada pendente no journal);
- `diagnosticsIntegratedOffline` e `diagnosticsIntegratedIncompatible` (rede sem `ITEMSTACK`);
- `diagnosticsTomsPumpIncompatible` e `diagnosticsTomsBatteryIncompatible`;
- `diagnosticsSendsOnlyOnChange`: duas avaliações com o mesmo estado → 1 envio; mudança → 2º envio; intervalo < 20 ticks respeitado;
- `diagnosticsIdleWithoutOpenTab`: menu fechado ou aba sem vínculo → nenhuma checagem (contador do serviço);
- 26.1.2 com redes reais: `diagnosticsAe2OutOfRange`, `diagnosticsAe2NoPower`, `diagnosticsRsPermissionDenied`, `diagnosticsSccOffline` (NeoForge), e `diagnosticsReachInvariant` (para cada backend real, `diagnose == NONE` ⇔ `canAccess`).
- Regressão: todos os GameTests e JUnit atuais seguem verdes nos três targets; `tools/verify-jar.mjs` confere as chaves novas e a classe do payload nos três JARs (na F1a, só no 1.21.1; o short "ID" também só é exigido lá até a F1b).

### Validação in-game (P12) — SP e servidor dedicado, nos três targets

1. Sem vínculo: aba do Deposit mostra ponto cinza e "Sem vínculo".
2. Vincular a um AE2 com Wireless Access Point: ponto verde em até 1 s.
3. Andar para fora do alcance: vermelho "Fora de alcance" com a aba aberta, sem mensagem no chat; voltar: verde.
4. Desligar a energia da rede AE2: "Rede sem energia"; religar: verde.
5. RS com segurança negando extração: Restock "Acesso negado"; Deposit verde. Permissão só de inserção num Auto-Smelting: âmbar "Parcial: só guarda".
6. Tom's: Pump e Battery mostram "A rede não aceita este recurso"; Deposit mostra verde ou "Inalcançável" fora do alcance do terminal.
7. SCC (NeoForge): antena offline → "Rede offline". ID: desativar o Omni → "Rede offline".
8. Quebrar o bloco vinculado: "Bloco de armazenamento ausente". Ir para longe até o chunk descarregar (servidor dedicado, view distance baixa): "Chunk do armazenamento descarregado" e o chunk **não** volta a carregar.
9. Pump com fluido pendente: âmbar "Conectado, recuperação pendente" + linha de pendência.
10. Crafting, Battery e Terminal: o ponto não sobrepõe botões, `StatusLabel` nem a grade; Terminal mostra o motivo no lugar de "offline".
11. `showTabStatusBadge = false`: rótulo volta exatamente ao visual atual.
12. Dois jogadores no servidor dedicado com mochilas diferentes no mesmo Access Point: cada um vê o próprio estado; sem lag perceptível com as abas abertas.

## Fases

| Fase | Entrega | Gate |
| --- | --- | --- |
| F0 | Usuário decide D1–D5; se D3 = (a), registrar a exceção em [UPGRADES.md#P06](../../UPGRADES.md#P06) com data | aprovação |
| F1a — piloto NeoForge 1.21.1 (**Implementada — aguardando validação in-game**, com o desvio aprovado abaixo) | `common` (estado, resolver, paleta, layout + testes); `diagnose` nos 5 adaptadores + registro; serviço; payload; ponto nas 12 abas; mensagem no Terminal; config `showTabStatusBadge`; lang EN/PT-BR | `:common:test`, `build`, GameTests do target, `verify-jar`, roteiro in-game passos 1–12 no 1.21.1 |
| F1b — portes (**Implementada — aguardando validação in-game**) | Forge 1.20.1 (sem SCC, `SimpleChannel`) e NeoForge 26.1.2 (redes reais) | mesmo gate nos três targets |
| F2 — opcional | `SignalTransitionTracker`, monitor fora da GUI, `SignalTransitionPayload`, `signalTransitionAlert`; detalhar R7 antes de começar | JUnit do tracker, GameTests de transição e cooldown, roteiro de alerta |

Cada fase é entregável sozinha; nenhuma mexe em save.

### Andamento da F1a (2026-12-16)

- Ajustes da revisão visual (N1, N2, R1, R2, R3) aprovados pelo CTO e incorporados acima.
- **Desvio aprovado pelo CTO em 2026-12-16:** `diagnosticsIntegratedIncompatible` não foi implementado como GameTest. Com Integrated Tunnels instalado (requisito do adaptador), a rede nativa expõe `ITEMSTACK` mesmo sem nenhuma interface de itens, então a avaliação devolve `CONNECTED` (e a inserção aceita 0). A checagem `INCOMPATIBLE` continua no código, coberta só pelo teste de mapeamento. Não enumeramos interfaces vazias para detectar esse caso (`P11`).
- **Cache na reabertura da aba (opção `(a)`, aprovada pelo CTO em 2026-12-16):** o cliente não descarta o estado ao fechar a aba, porque descartá-lo deixava a aba presa em `CHECKING` quando fechar e reabrir caíam no mesmo tick do servidor. Ver "Estado inicial no cliente".
- A F1b precisa repetir os textos de N2, as chaves novas e estender o escopo do `verify-jar` aos outros targets.

### Andamento da F1b (2026-12-16)

- Forge 1.20.1 (AE2 15.x, RS1, Tom's, Integrated Dynamics; sem SCC) e NeoForge 26.1.2 (AE2, RS2, Tom's, Integrated Dynamics, SCC) portados, com o mesmo contrato, textos e config do piloto.
- Achados de R1 e R5 registrados em [Riscos](#riscos). O ajuste de R1 também alterou o adaptador RS do 1.21.1.
- Os cenários com redes reais (`diagnosticsAe2*`, `diagnosticsRs*`, `diagnosticsSccOffline`, `diagnosticsReachInvariant`) rodam no 26.1.2; o desvio de `diagnosticsIntegratedIncompatible` vale para os três targets.
- `verify-jar` confere as chaves de diagnóstico, o short "ID" e a classe do payload nos três JARs.
- Pendente: o roteiro de validação in-game (P12), em singleplayer e servidor dedicado, nos três targets.
