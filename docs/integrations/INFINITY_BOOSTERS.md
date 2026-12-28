# Infinity Boosters (AE2 e Refined Storage) — plano técnico

Estado: **Implementado — aguardando validação in-game** (2026-12-16). Em 2026-12-25 o [porte 26.3](../PORT_26_3.md) adotou o AE Infinity Booster 2.1.2, e o smoke de cliente desse target conferiu os dois cards; o RS Infinity Booster não tem versão 26.3. Decisões aprovadas pelo CTO em 2026-12-16: D1 = (b), D2 = remover o pré-gate de dimensão, D3 = opt-in `-PinfinityBoosters`, depois ampliado pelo pedido do usuário em 2026-12-16: os run clients carregam os boosters por padrão (ver [Dependências](#dependências)). Issue #15. Branch `feat/infinity-booster-support` a partir de `main` @3430062.
Premissas aplicáveis: P01, P02, P03, P04, P11, P12 ([UPGRADES.md](../UPGRADES.md)).

## Objetivo

Quando um card de [AE Infinity Booster](https://modrinth.com/mod/aeinfinitybooster) (`aeinfinitybooster`) ou de
[RS Infinity Booster](https://modrinth.com/mod/rsinfinitybooster) (`rsinfinitybooster`) estiver **em uso na rede vinculada**, os upgrades remotos
(itens, fluidos, energia, terminal e todos que passam pelos adaptadores) alcançam a rede como o terminal sem fio nativo alcançaria:
Infinity Card = qualquer distância na mesma dimensão; Dimension Card = qualquer distância e qualquer dimensão. Sem os mods, nada muda.

## O que existe hoje (auditado)

- Os registries (`StorageAdapterRegistry`, `FluidStorageAdapterRegistry`, `EnergyStorageAdapterRegistry`) já resolvem cross-dimensão
  (`server.getLevel(endpoint.dimension())`, `level.isLoaded`, `mayInteract`). **Só os adaptadores bloqueiam** outra dimensão ou distância.
- AE2 (3 targets, lógica idêntica): `Ae2StorageAdapter.Target.isReachable`, `Ae2FluidStorageAdapter.isReachable`, `Ae2EnergyStorageAdapter.isReachable`
  exigem mesma dimensão + access point vinculado ativo + nó ativo + grid energizada (energia: `energy().isEmpty()`) + `distanceToSqr <= range*range`.
- RS 1.20.1 (RS 1.12.4): `RefinedStorageAdapter.canAccess` itera `getNodeGraph().all()` por `IWirelessTransmitter` ativo na dimensão do jogador
  (`distToCenterSqr < (long) range*range`). Fluido e energia repetem o laço com um pré-gate extra `source.dimension() == endpoint.dimension()`.
- RS 1.21.1/26.1.2: os 3 adaptadores delegam a `NetworkItemPlayerValidator.isValid(PlayerCoordinates)` da rede. Sem gate próprio.

## Comportamento dos boosters (bytecode auditado, 2026-12-16)

| Mod / target | Infinity Card | Dimension Card | Efeito em nós |
| :-- | :-- | :-- | :-- |
| AEIB 2.1.2, 4 targets | mixin em `WirelessTerminalMenuHost.testWap`: WAP ativo, `instanceof WirelessAccessPointBlockEntity`, card no slot 0 de `getInternalInventory()`, mesma dimensão → alcance ilimitado | idem, qualquer dimensão | **nenhum** (lógica fica no terminal) |
| RSIB 2.0.0, 1.20.1 | mixin `getRange()` do transmissor → `Integer.MAX_VALUE` | `MixinNetworkItemManager`: `network.canRun()` + algum nó ativo `instanceof ICardHolder` com `rsib$hasDimensionCard()` → abre sem checar alcance | alcance já vem pelo nosso laço; dimensão **não** |
| RSIB 2.0.0, 1.21.1/26.1.2 | `WirelessTransmitterRangeModifier` nativo → `Integer.MAX_VALUE` | mixin `rsib$isValidInAnyDimension` no validador do transmissor | **tudo já vem pelo validador** |

AE2 nativo aceita **qualquer** WAP da grid (`grid.getMachines(WirelessAccessPointBlockEntity.class)`), e os cards de AEIB valem em qualquer um deles.
Os dois boosters fazem chunk loading e consumo extra de energia por conta própria (config deles); nós não fazemos nenhum dos dois (P03).

## Contratos

### `common` — regra pura (testada sem Minecraft)

`common/src/main/java/com/radaeli/sophisticatedbackpacksdigitalstoragesexpansion/storage/InfinityBoosterCoverage.java`, package-private,
no mesmo pacote `storage` dos adaptadores (o srcDir de `common` é compilado junto em cada target, igual ao padrão de `SccCoverage`):

```java
enum Card { NONE, INFINITY, DIMENSION }
static boolean covers(Card card, boolean sameDimension, boolean withinNativeRange)
    // = card == DIMENSION || (sameDimension && (card == INFINITY || withinNativeRange))
```

`withinNativeRange` é calculado pelo chamador e preserva a fronteira atual de cada backend (AE `<=`, RS `<`).

### AE2 — 3 targets, mesmo código (P01)

1. `storage/AeInfinityBoosterAccess` (novo, package-private, único arquivo que importa `uk.co.hexeption.aeinfinitybooster.*`):
   `static InfinityBoosterCoverage.Card card(IWirelessAccessPoint ap)` → `NONE` salvo se `ap.isActive()` e `ap instanceof WirelessAccessPointBlockEntity wap`;
   lê `wap.getInternalInventory().getStackInSlot(0).getItem()` e testa `instanceof InfinityCard` / `instanceof DimensionCard` (classes estáveis nas 3 versões;
   **não** usar `ModItems`, que muda entre `RegistryObject` e `DeferredItem`).
2. `storage/Ae2WirelessReach` (novo, package-private, só AE2): `static boolean reachable(IWirelessAccessPoint linked, SourceLocation source)`.
   - Mantém as pré-condições atuais: `linked.isActive()`, nó acionável ativo, grid não nula e energizada.
   - Testa o WAP vinculado: `covers(card, mesmaDimensão, distSqr <= range*range)`, com `card = BOOSTER ? AeInfinityBoosterAccess.card(linked) : NONE`.
   - Se falhar **e** `BOOSTER`, varre `grid.getMachines(WirelessAccessPointBlockEntity.class)` e aceita o primeiro WAP ativo com card ≠ `NONE` que cubra
     (`withinNativeRange = false` para os demais: alcance finito continua só no vinculado; ver D1).
   - Dimensão do WAP: `ap.getLocation().getLevel().dimension()`. `BOOSTER = ModList.get() != null && ModList.get().isLoaded("aeinfinitybooster")`,
     mesmo padrão de `APPLIED_FLUX` em `Ae2EnergyStorageAdapter`.
3. Os 3 adaptadores AE2 trocam o corpo de `isReachable` por `Ae2WirelessReach.reachable(...)`; energia não repete o teste de rede, já feito pelo helper.

### Refined Storage 1.20.1 (P01)

1. `storage/RsInfinityBoosterAccess` (novo, package-private, único que importa `uk.co.hexeption.rsinfinitybooster.init.ICardHolder`):
   `static boolean hasActiveDimensionCard(INetwork n)` = `n.canRun()` && algum nó de `n.getNodeGraph().all()` com `node.isActive()`,
   `node instanceof ICardHolder h` e `h.rsib$hasDimensionCard()` (cópia fiel de `MixinNetworkItemManager`).
2. `storage/RefinedStorageWirelessReach` (novo, package-private): `static boolean reachable(INetwork n, SourceLocation source)` =
   `(BOOSTER && RsInfinityBoosterAccess.hasActiveDimensionCard(n))` || laço atual de `IWirelessTransmitter`. `BOOSTER` testa `isLoaded("rsinfinitybooster")`.
3. `RefinedStorageAdapter`, `RefinedStorageFluidStorageAdapter`, `RefinedStorageEnergyStorageAdapter`: permissão continua antes; depois chamam o helper.
   O pré-gate de dimensão de fluido/energia sai (D2). A Infinity Card já funciona pelo `getRange()` com mixin, sem código nosso.

### Refined Storage 1.21.1 e 26.1.2

**Sem mudança de Java.** Os adaptadores já delegam aos validadores que o RSIB altera. Só entram no roteiro manual.

### Invariantes

- Vínculo, NBT/DataComponents e pacotes não mudam (P02). Tudo roda no servidor (P04).
- O registry continua exigindo o chunk do endpoint carregado: sem chunk loading do booster → `ENDPOINT_UNLOADED`, como hoje (P03).
- Nenhuma classe de booster é carregada sem o mod: imports só nos dois `*InfinityBoosterAccess`, chamados atrás do `BOOSTER`.
- Custo (P11): o teste do vinculado vem primeiro; a varredura AE2 só roda se ele falhar e é curto-circuitada; o laço RS já existia.

## Dependências (nunca dentro do JAR do addon; sem entrada em `mods.toml`)

| Target | Compile-only | Runtime (run client sempre; demais runs só com `-PinfinityBoosters`; nunca em testes automatizados) |
| :-- | :-- | :-- |
| 1.20.1 | `modCompileOnly 'maven.modrinth:aeinfinitybooster:vBYlXz92'`, `modCompileOnly 'maven.modrinth:rsinfinitybooster:A8nPq92k'` | só `modRuntimeOnly` do RS + `rsinfinitybooster-A8nPq92k.jar` em `profileClientFiles`. AE: sem runtime (ver nota abaixo) |
| 1.21.1 | `compileOnly 'maven.modrinth:aeinfinitybooster:o6wxxkpj'` | `localRuntime` de AE `o6wxxkpj` e RS `maven.modrinth:rsinfinitybooster:NBulw2vg` |
| 26.1.2 | 2 entradas novas em `dependencies.lock.json` (ids `aeinfinitybooster`, `rsinfinitybooster`) — `compileOnly files(paths.values())` já cobre | `localRuntime` das entradas, fora do mapa `profiles` (que também alimenta `testRuntimeOnly`) |

Em cada target, o runtime só inclui o booster do backend presente no perfil ativo (AE com `ae2`, RS com `refinedstorage`).
Os run clients (`runClient`) carregam esses boosters automaticamente; `gameTest` e `server` não, a menos que `-PinfinityBoosters` seja passado.
Consequência no 26.1.2: o perfil padrão `none` não tem AE2 nem RS, então o run client não recebe boosters sem `-PbackendProfile=ae2|rs|all`.

**AEIB no 1.20.1 (2026-12-16):** o JAR de `2.1.2 mc1.20.1` (CurseForge, SHA-256 `42EDDDD6C3DC662365DD1A400688C533F5D395859830D1C650038B3C2A3655DC`) não inclui refmap: `aeinfinitybooster.mixins.json` não tem a chave `refmap`, e não há `.refmap.json` no JAR. **Teste em 2026-12-16 (servidor de desenvolvimento 1.20.1, perfil `ae2`, com o JAR ligado, após aceite do EULA pelo usuário):** o mixin `MixinWirelessBlockEntityRemove` falhou com `InvalidInjectionException` (`could not find any targets matching 'm_7651_' ... No refMap loaded`), e o servidor caiu. O AE foi então desligado do run client 1.20.1; só o RS é carregado ali. O JAR continua em `libs/1.20.1` (ignorado pelo Git) caso se obtenha uma versão com refmap. A validação manual de AE2 + AEIB nesse
target é feita numa instância Forge 1.20.1 de produção com o JAR do addon, o AE2 e o AEIB.

Lock 26.1.2 (versão `2.1.2+mc26.1.2` / `2.0.0+mc26.1.2`):
- AE: `aeinfinitybooster-neoforge-2.1.2+mc26.1.2.jar`, `https://cdn.modrinth.com/data/VQhDBNs8/versions/16RcW9TO/aeinfinitybooster-neoforge-2.1.2%2Bmc26.1.2.jar`,
  sha256 `3dcff809222b233967f5ff965bf480a40d51c889720629d7c44a4615bff2be91`.
- RS: `rsinfinitybooster-neoforge-2.0.0+mc26.1.2.jar`, `https://cdn.modrinth.com/data/Sjzdj2cy/versions/teAELCRZ/rsinfinitybooster-neoforge-2.0.0%2Bmc26.1.2.jar`,
  sha256 `128e1746c63fc73d142a64a6092b784447f1b503e747558a4f16d97694a436cf`.

Faixas declaradas pelos boosters batem com o que está fixado: AE2 15.4.11 (≥15.4.0), 19.2.18 (≥19.2.0), 26.1.13-beta (≥26.1.9-alpha); RS 1.12.4 (≥1.12.0).

## Decisões (recomendação marcada)

- **D1 — de onde vêm os cards AE2.** (a) só do WAP vinculado; (b) **recomendado:** de qualquer WAP ativo da grid vinculada, com alcance finito
  continuando só no vinculado; (c) qualquer WAP da grid também para alcance finito (100% nativo). (b) cumpre "em uso na rede" com o menor desvio.
  Exige adendo datado em P03 e na linha AE2 da tabela de `ARCHITECTURE.md`.
- **D2 — pré-gate de dimensão em fluido/energia RS 1.20.1.** **Recomendado:** remover, ficando igual ao adaptador de itens e ao RS nativo
  (transmissor da rede na dimensão do jogador passa a valer também sem booster). Alternativa: manter o gate depois do teste do Dimension Card.
- **D3 — runtime manual.** **Recomendado:** propriedade opt-in `-PinfinityBoosters` sobre os perfis existentes. Alternativa: perfis novos (`ae2ib`, `rsib`).

## Testes

- Unitário novo: `common/src/test/java/.../storage/InfinityBoosterCoverageTest.java` — `NONE` respeita a fronteira e a dimensão;
  `INFINITY` ignora distância só na mesma dimensão; `DIMENSION` ignora as duas. Roda em `:common:test`.
- Regressão sem boosters: `checkAll` e os `verify-*` existentes, perfis `none` e `all`/`full` como hoje.

## Integração no merge com `feat/connection-diagnostics`

Esta branch é independente, sobre `main` @3430062; a `feat/connection-diagnostics` (PR #18) reescreve os mesmos métodos. Ao integrar a segunda PR,
**não escolher só um lado do conflito** em `Ae2StorageAdapter.isReachable` (3 targets) nem em `RefinedStorageAdapter.canAccess` (1.20.1):

- levar `Ae2WirelessReach` e `RsInfinityBoosterAccess.hasActiveDimensionCard` (atrás do `BOOSTER`) para dentro de `diagnose(...)`, antes de `WRONG_DIMENSION`/`OUT_OF_RANGE`;
- manter `isReachable`/`canAccess` derivados de `diagnose(...) == ReachFailure.NONE`;
- no roteiro P12, conferir também a aba de diagnóstico.

## Roteiro manual (P12: singleplayer + servidor dedicado, por target)

1. Sem boosters: nada quebra; alcance nativo igual ao de hoje.
2. AE2 + Infinity Card no WAP vinculado: longe na mesma dimensão → acessa; outra dimensão → não acessa.
3. AE2 + Dimension Card: outra dimensão → acessa. Desligar energia ou remover o card → bloqueia.
4. AE2 com o card num **segundo** WAP da mesma grid (D1): acessa; WAP desativado → bloqueia.
5. RS com os mesmos cenários 2–3 no transmissor; rede sem energia → bloqueia.
6. Chunk loading do booster desligado e endpoint descarregado → status `ENDPOINT_UNLOADED`, sem crash.

## Riscos

- RSIB tem licença `LicenseRef-Custom`: só compile/runtime local, JAR fora do Git (`libs/` ignorado), nunca redistribuído. AEIB é LGPL-3.0-only.
- `rsib$hasDimensionCard` é API interna de mixin: se o RSIB mudar o nome, o `instanceof`/chamada quebra só no 1.20.1 → `NoSuchMethodError`
  contido em `RsInfinityBoosterAccess` (o Developer deve capturar `LinkageError` lá e devolver `false`).
- Mesmo cuidado em `AeInfinityBoosterAccess` se `InfinityCard`/`DimensionCard` mudarem de pacote.
- Rebornstorage (só 1.20.1): o RSIB aplica mixin no transmissor avançado; fora do escopo, coberto se ele implementar `ICardHolder`.

## Arquivos que o Developer toca

- Novo: `common/.../storage/InfinityBoosterCoverage.java`, `common/src/test/java/.../storage/InfinityBoosterCoverageTest.java`.
- Por target (1.20.1, 1.21.1, 26.1.2): novos `AeInfinityBoosterAccess.java`, `Ae2WirelessReach.java`; editar `Ae2StorageAdapter`,
  `Ae2FluidStorageAdapter`, `Ae2EnergyStorageAdapter`.
- Só 1.20.1: novos `RsInfinityBoosterAccess.java`, `RefinedStorageWirelessReach.java`; editar os 3 adaptadores `RefinedStorage*`.
- Build: `targets/1.20.1/forge/build.gradle`, `targets/1.21.1/neoforge/build.gradle`, `targets/26.1.2/dependencies.lock.json`,
  `gradle/audited-dependencies.gradle`; doc `libs/README.md`.
- Docs: adendo P03 em `docs/UPGRADES.md`, linha AE2 em `docs/ARCHITECTURE.md`, estado deste arquivo.
