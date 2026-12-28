# XP Pump remoto — plano de implementação

> **Plano oficial** · Promovido de [docs/roadmap/complementos/XP_PUMP.md](../roadmap/complementos/XP_PUMP.md) com as decisões aprovadas em 2026-12-02.

## 1. Objetivo e comportamento

Adicionar `remote_xp_pump_upgrade` (namespace `sophisticated_backpacks_digital_storages_expansion`). Permite armazenar e recuperar experiência do jogador como fluido de XP usando a rede digital vinculada ou o tanque local da mochila, além de reparar automaticamente itens com encantamento *Mending* (Remendo) diretamente do estoque remoto de XP.

Decisões aprovadas:
- **Fluido depositado na rede (combinar primeiro):** ao depositar XP do jogador na rede vinculada, tentar **combinar primeiro** com fluidos compatíveis com `ModFluids.EXPERIENCE_TAG` já presentes na rede (ordenando deterministicamente por maior quantidade em estoque entre os que aceitarem inserção na simulação). Para qualquer restante, ou quando não houver fluido de XP na rede, depositar `ModFluids.XP_STILL.get()`. No tanque local, seguir a mesma regra de combinar com o fluido de XP já presente no tanque antes de `ModFluids.XP_STILL.get()`.
- **Transferências manuais sem teto:** os botões manuais de guardar/retirar níveis ou todo o XP **não têm teto** artificial por clique. Operações muito grandes são fatiadas internamente em lotes múltiplos de 20 mB (até `1_000_000_000` mB por lote para não exceder `int` em `FluidStack`), repetindo até concluir toda a transferência solicitada ou esgotar estoque/capacidade.

Comportamento previsto:
- **Modos nativos de automação:** manter `AutomationDirection` (`INPUT` padrão, `OUTPUT`, `KEEP`, `OFF`), nível-alvo configurável (`10` padrão), `levelsToStore` (`1` padrão), `levelsToTake` (`1` padrão), `mendItems` (`true` padrão) e os quatro botões manuais (`TAKE_ALL`, `TAKE`, `STORE`, `STORE_ALL`).
- **Prioridade ([P05](../UPGRADES.md#P05)):** oferece **Rede primeiro / Mochila primeiro** (padrão **Rede primeiro**), consultando o tanque local apenas se instalado e apenas para a sobra ou déficit real. Com rede compatível conectada, dispensa `TankUpgrade` na mochila.
- **Taxa nativa:** `20` mB = `1` ponto de XP (`XpHelper.RATIO`). Nenhuma conversão perde fração de ponto; transferências são sempre alinhadas a múltiplos de 20 mB.
- **Contexto ([P04](../UPGRADES.md#P04)):** automação no `tick` (níveis e Mending) atua **somente no portador** (`ServerPlayer` real, vivo, não espectador, não `FakePlayer`); mochila colocada pausa o `tick` automático. Ações manuais pela GUI funcionam em mochila carregada e colocada via `UpgradeOperationContext` (usando a posição real da mochila para alcance).
- **Backend sem fluidos:** Tom’s Simple Storage permite vínculo ([P02](../UPGRADES.md#P02)), exibe **“Esta rede não oferece suporte à transferência de fluidos.”** e pausa toda a função, inclusive com tanque local (mesma política do [Remote Pump](PUMP.md)).

## 2. Premissas aplicáveis

[P01](../UPGRADES.md#P01), [P02](../UPGRADES.md#P02), [P03](../UPGRADES.md#P03), [P04](../UPGRADES.md#P04), [P05](../UPGRADES.md#P05), [P06](../UPGRADES.md#P06), [P07](../UPGRADES.md#P07), [P08](../UPGRADES.md#P08), [P09](../UPGRADES.md#P09), [P10](../UPGRADES.md#P10), [P11](../UPGRADES.md#P11) e [P12](../UPGRADES.md#P12).

## 3. Estado atual e APIs verificadas

- **Contratos compartilhados existentes:**
  - `FluidStorageAdapterRegistry`, `FluidStorageTarget`, `FluidStorageConnection`, `FluidStorageKey`, `FluidStorageAmount`, `FluidDelivery`, `FluidTransferGuard`, `GuardedFluidHandler` e `BackpackFluidCapabilityMixin`.
  - **Importante:** `PumpFluidHandlerFacade` impõe `MAX_OPERATION_MB = 1_000` (1 balde). Como o XP Pump manual não tem teto, `XpPumpService` **não** usa `PumpFluidHandlerFacade`; opera diretamente sobre `FluidStorageTarget` (`long` mB) e o handler local (`IStorageFluidHandler` em 1.20.1/1.21.1; `LocalFluidAccess` em 26.1.2).
- **APIs auditadas nos JARs fixados:**
  - `XpPumpUpgradeWrapper`: defaults `direction = AutomationDirection.INPUT`, `level = 10`, `levelsToStore = 1`, `levelsToTake = 1`, `mendItems = true`, `COOLDOWN = 5`.
  - `XpPumpUpgradeItem`: `getXpPumpUpgradeConfig()` expõe `maxXpPointsPerMending` e `mendingOn`.
  - `ModFluids.EXPERIENCE_TAG` e `ModFluids.XP_STILL` em `sophisticatedcore`.
  - `XpHelper`: `RATIO = 20`, `getExperienceForLevel`, `getPlayerTotalExperience`, `liquidToExperience`, `experienceToLiquid`.
  - 1.21.1/26.1.2 usam `ModCoreDataComponents.AUTOMATION_DIRECTION`, `LEVEL`, `LEVELS_TO_STORE`, `LEVELS_TO_TAKE`, `MEND_ITEMS` e `EnchantmentEffectComponents.REPAIR_WITH_XP`.
  - 1.20.1 Forge usa `NBTHelper` com as chaves `"direction"`, `"level"`, `"levelsToStore"`, `"levelsToTake"`, `"mendItems"` e `Enchantments.MENDING`.

## 4. Arquitetura e implementação

- **`common` (`xp/XpTransferPlanner.java`):** cálculo puro sem dependências de Minecraft: conversão pontos ↔ mB (`20` mB/XP), cálculo exato de níveis em `long` sem overflow, alinhamento por múltiplos de `20` mB, fatiamento em lotes `MAX_CHUNK_MB = 1_000_000_000`, ordenação determinística de fluidos existentes para combinar primeiro e cálculo de Mending.
- **Item e conflitos ([P06](../UPGRADES.md#P06), [P07](../UPGRADES.md#P07)):**
  - `RemoteXpPumpUpgradeItem` estende `LinkedStorageUpgradeItem`, limite 1 por mochila, conflito bidirecional com `XpPumpUpgradeItem`.
  - Receita `sophisticatedcore:upgrade_next_tier` padrão [P07](../UPGRADES.md#P07) com `sophisticatedbackpacks:xp_pump_upgrade` no centro, preservando componentes/NBT nativos na conversão.
- **Reserva sem teto de 1.000 mB (`XpFluidReservation`):**
  - Persiste estado (`RESERVED`, `RECOVERING`, `IN_FLIGHT`), `remote_origin`, identidade unitária do fluido (`amount = 1`) e `amount_mb` (`long`) separado — padrão R03 de [ARCHITECTURE.md](../ARCHITECTURE.md).
  - Bloqueia troca de vínculo e desvínculo (`canChangeBinding`) enquanto houver reserva pendente ([P09](../UPGRADES.md#P09)).
- **Wrapper, Container e Aba:**
  - `RemoteXpPumpUpgradeWrapper` estende `PriorityLinkedStorageUpgradeWrapper` e implementa `ITickableUpgrade`.
  - `RemoteXpPumpUpgradeContainer` sincroniza os controles nativos e executa ações manuais (`storeLevels`, `storeAllExperience`, `takeLevels`, `takeAllExperience`) via `handleAction` (1 ação por tick, validação server-side).
  - `RemoteXpPumpUpgradeTab` replica os botões e UVs do `XpPumpUpgradeTab` nativo (`DIRECTION`, `LevelSelector`, `MEND_ITEMS`, `TAKE_ALL`, `TAKE`, `STORE`, `STORE_ALL`) + `SourcePriorityControl`, status de vínculo e rótulo de pendência/incompatibilidade.

## 5. Matriz de compatibilidade por backend

| Backend | Suporte | Observações |
| --- | --- | --- |
| AE2 | Sim | `Ae2FluidStorageAdapter` (`AEFluidKey`, energia, canal, alcance, permissão). |
| Refined Storage | Sim | `RefinedStorageFluidStorageAdapter` (`FluidResource`, `INSERT`/`EXTRACT` independentes). |
| Integrated Dynamics + Tunnels | Sim | `IntegratedDynamicsFluidStorageAdapter` (Omni + `IntegratedPositionScope`). |
| SCC (NeoForge) | Sim | `SccFluidStorageAdapter` (fluidos de XP sem componentes extras). |
| Tom's Simple Storage | Incompatível | Vínculo permitido; exibe mensagem de incompatibilidade de fluidos e pausa a função, mesmo com tanque local. |

## 6. Fluxo operacional, falhas e ciclo de vida

1. Abrir `FluidTransferGuard` antes de conectar/consultar a rede ([P10](../UPGRADES.md#P10)).
2. Se houver `XpFluidReservation` pendente: em `IN_FLIGHT` pausa em quarentena; em `RESERVED`/`RECOVERING` recupera primeiro (mesmo com upgrade desativado).
3. Se `UNSUPPORTED_FLUIDS` (Tom's), encerra imediatamente sem usar o tanque local.
4. **Store:** ordena armazenamento primário e secundário por `SourcePriority`; na rede combina com fluidos `EXPERIENCE_TAG` existentes por ordem decrescente de estoque e usa `XP_STILL` para o restante; debita do jogador apenas os pontos inteiros correspondentes aos mB realmente aceitos.
5. **Take / Mending:** extrai múltiplos de 20 mB em ordem de prioridade, persiste `XpFluidReservation` antes de aplicar XP/reparo ao jogador e limpa a reserva após concluir. Sobra retorna à recuperação segura (`IN_FLIGHT` antes de chamadas externas).

## 7. Validação e aceitação

- [x] Testes unitários `common`: `.\gradlew.bat :common:test --console=plain` (`XpTransferPlannerTest`: conversões, alinhamento 20 mB, níveis altos, fatiamento, ordenação para combinar primeiro, Mending).
- [x] Testes automatizados por target (`1.21.1`, `1.20.1`, `26.1.2`): conversão `upgrade_next_tier`, conflito bidirecional com `XpPumpUpgradeItem`, store combinando fluido XP existente antes de `XP_STILL`, store/take sem teto (> 1.000 mB), prioridade, Mending sem tanque local, Tom's pausado, `FluidTransferGuard`, reserva/quarentena com `amount_mb > 1000` e desvínculo bloqueado:
  - NeoForge `1.21.1`: `.\gradlew.bat :neoforge:check --console=plain` (JUnit + `verifyIntegratedResources` + `verify-jar.mjs` com 10 upgrades) e `.\gradlew.bat :neoforge:check -PbackendProfile=full --console=plain` (16/16 GameTests, `verifyIntegratedJar`).
  - Forge `1.20.1`: `.\gradlew.bat :forge:check --console=plain` (17/17 GameTests incluindo `RemoteXpPumpUpgradeTest` dentro do runtime Forge, `verifyForgeResources` + `verifyForgeProductionJar`), `.\gradlew.bat :forge:check -PbackendProfile=full --console=plain` (32/32 GameTests) e `node tools\verify-jar.mjs ... 1.20.1 forge ...` (10 upgrades).
  - NeoForge `26.1.2`: `.\gradlew.bat :neoforge:test --console=plain` (106 JUnit tests incluindo `RemoteXpPumpUpgradeTest`) e `.\gradlew.bat :neoforge:check -PbackendProfile=all --console=plain` (126 GameTests em redes reais, 7 testes de reinício `runRestartVerify`, `verifyIntegratedResources` / `verify-jar.mjs` com 10 upgrades).
- [x] GameTests em redes reais `26.1.2` (`UpgradeNetworkGameTests`): `xp_pump` e `xp_pump_backpack_first` aprovados nas 4 redes com fluidos (AE2, RS, SCC, Integrated Dynamics) + incompatibilidade explícita no Tom's Simple Storage.
- [ ] **Validação manual em jogo ([P12](../UPGRADES.md#P12)):** pendente de sessão em jogo (GUI, single player, servidor dedicado e redes reais).

[Critérios comuns](../UPGRADES.md#P12) · [Voltar ao catálogo](../UPGRADES.md)

## Target NeoForge 26.3

P01–P12: o [porte 26.3](../PORT_26_3.md) preserva o comportamento desta função com AE2, Tom's e Integrated Dynamics; Refined Storage e SCC não têm versão 26.3. O fluido de XP passa por `FluidTanks`; Tom's continua recusando fluidos. O smoke de cliente clica em guardar, retirar e nos dois botões de tudo, e confere que nenhum ponto de XP se perde. Evidências e limites no registro do porte.
