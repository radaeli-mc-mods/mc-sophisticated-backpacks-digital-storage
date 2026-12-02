# Remote XP Pump — plano de implementação

> **Tema:** [Complementos Sophisticated](../COMPLEMENTOS.md) · **Estado:** promovido para plano oficial em [docs/upgrades/XP_PUMP.md](../../upgrades/XP_PUMP.md) (decisões aprovadas: tentar combinar fluido de XP existente na rede primeiro; transferências manuais sem teto).

## 1. Objetivo e comportamento

Adicionar `remote_xp_pump_upgrade` (namespace `sophisticated_backpacks_digital_storages_expansion`). Permite armazenar e recuperar experiência do jogador como fluido de XP usando a rede digital vinculada ou o tanque local da mochila, além de reparar automaticamente itens com encantamento *Mending* (Remendo) diretamente do estoque remoto de XP.

Comportamento previsto:
- **Modos nativos de automação:** manter `AutomationDirection` do Sophisticated (`KEEP`, `INPUT`, `OUTPUT`, `OFF`), o nível-alvo configurável (`level`), a opção `mendItems` e os botões manuais de guardar/retirar níveis ou todo o XP.
- **Prioridade ([P05](../../UPGRADES.md#P05)):** oferece **Rede primeiro / Mochila primeiro** (padrão **Rede primeiro**), consultando o tanque local apenas se instalado e apenas para a sobra ou déficit real. Com rede compatível conectada, **dispensa o Tank Upgrade na mochila**.
- **Compatibilidade de fluidos de XP:** na **saída para a rede**, deposita o fluido de XP nativo do Sophisticated (`sophisticatedcore:xp_still` ou equivalente da versão); na **entrada da rede** (para níveis ou Mending), aceita fluidos compatíveis com a tag de experiência configurada pelo Sophisticated (ex.: `c:experience` em 1.21.1+/26.1.2 e `forge:experience` em 1.20.1) respeitando a taxa de conversão nativa (20 mB = 1 ponto de XP).
- **Contexto ([P04](../../UPGRADES.md#P04)):** automação de Mending e transferência de XP atuam **somente no portador** (`ServerPlayer` válido). Ações manuais pela GUI exigem menu/aba validados no servidor, igual ao Deposit/Restock.
- **Backend sem fluidos:** Tom’s Simple Storage permite vínculo (por [P02](../../UPGRADES.md#P02)), exibe **“Esta rede não suporta fluidos”** e pausa toda a função, inclusive com tanque local (mesma regra do [Remote Pump](../../upgrades/PUMP.md)).

## 2. Premissas aplicáveis

[P01](../../UPGRADES.md#P01), [P02](../../UPGRADES.md#P02), [P03](../../UPGRADES.md#P03), [P04](../../UPGRADES.md#P04), [P05](../../UPGRADES.md#P05), [P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07), [P08](../../UPGRADES.md#P08), [P09](../../UPGRADES.md#P09), [P10](../../UPGRADES.md#P10), [P11](../../UPGRADES.md#P11) e [P12](../../UPGRADES.md#P12).

## 3. Estado atual, APIs verificadas e contratos propostos

- **Já existente no addon:**
  - `FluidStorageAdapterRegistry`, `FluidStorageTarget`, `FluidStorageConnection`, `FluidStorageKey`, `FluidStorageAmount`, `FluidDelivery`, `FluidTransferGuard`, `GuardedFluidHandler` e Mixin `BackpackFluidCapabilityMixin` (nos três targets).
  - `PriorityLinkedStorageUpgradeWrapper` / `PriorityLinkedStorageUpgradeContainer` / `RemoteSourcePriorityButton`.
  - `PumpReservation` como referência de reserva persistida de fluidos com `IN_FLIGHT` / quarentena.
- **Verificado nos JARs fixados (`sophisticatedcore-1.21.1-1.5.1.2341.jar`):**
  - `XpPumpUpgradeItem` e `XpPumpUpgradeWrapper` implementam `ITickableUpgrade`, expõem `getDirection`/`setDirection`, `getLevel`/`setLevel`, `getLevelsToStore`/`setLevelsToStore`, `getLevelsToTake`/`setLevelsToTake`, `shouldMendItems`/`setMendItems`, `takeLevelsFromPlayer`, `takeAllExperienceFromPlayer`, `giveLevelsToPlayer`, `giveAllExperienceToPlayer`.
  - `XpHelper` do Sophisticated Core faz a conversão entre níveis, pontos de XP e mB de fluido (confirmar assinaturas nos JARs de 1.20.1 e 26.1.2 antes da implementação).
- **Contratos novos propostos:**
  - Em `common`: `XpTransferPlanner` (cálculo puro sem tipos Minecraft: pontos de XP ↔ mB, teto por operação, planejamento de divisão entre primário/secundário para armazenar, retirar e reparar Mending).
  - Por target: `RemoteXpPumpService` (orquestração de `FluidStorageTarget` + tanque local + `FluidTransferGuard` + jogador), `XpFluidReservation` (reserva de fluido de XP extraído antes de aplicar ao jogador ou devolver sobra).

## 4. Arquitetura e implementação

- **Item e registro ([P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07)):**
  - `RemoteXpPumpUpgradeItem` estendendo `LinkedStorageUpgradeItem`, limite de 1 por mochila, conflito bidirecional com `XpPumpUpgradeItem` nativo via `UpgradeConflictDefinition`.
  - Receita 3×3 padrão [P07](../../UPGRADES.md#P07) com `sophisticatedbackpacks:xp_pump_upgrade` no centro (ou `sophisticatedcore:upgrade_next_tier` preservando configurações de nível/direção/Mending).
  - Incluir em `data/sophisticatedbackpacks/tags/item/upgrade.json` (e `tags/items/` no Forge 1.20.1).
- **Wrapper, Container e Aba:**
  - `RemoteXpPumpUpgradeWrapper` estende `PriorityLinkedStorageUpgradeWrapper`, implementa `ITickableUpgrade` e persiste direção, nível-alvo, `mendItems`, prioridade e eventual `XpFluidReservation`.
  - `RemoteXpPumpUpgradeContainer` delega os controles nativos (direção, níveis, Mending) e valida ações manuais (`storeLevels`, `storeAll`, `takeLevels`, `takeAll`) com limite de 1 ação manual por tick do container.
  - `RemoteXpPumpUpgradeTab` reutiliza os widgets nativos de `XpPumpUpgradeTab` (botões +/- níveis, direção, Mending) + `RemoteSourcePriorityButton` + resumo de vínculo no rodapé.
- **Compatibilidade multiloader:**
  - `common`: `XpTransferPlanner` e máquina de estados da reserva de XP.
  - `1.20.1/forge`: NBT no `ItemStack`, tag `forge:experience`, `FluidStack` Forge.
  - `1.21.1/neoforge`: `DataComponent` dedicado, tag `c:experience`, `FluidStack` NeoForge.
  - `26.1.2/neoforge`: `LocalFluidAccess` transacional para o tanque local antes de mutar o backend remoto imediato, mantendo o mesmo padrão de custódia do [Remote Pump](../../upgrades/PUMP.md).

## 5. Matriz de compatibilidade por backend

| Backend | Suporte | Observações |
| --- | --- | --- |
| AE2 | Sim | Usa `AEFluidKey` via `Ae2FluidStorageAdapter`; valida energia, canal, alcance e permissão do jogador. |
| Refined Storage | Sim | Usa `FluidResource` via `RefinedStorageFluidStorageAdapter`; distingue `INSERT` e `EXTRACT`. |
| Integrated Dynamics + Tunnels | Sim | Usa `IntegratedDynamicsFluidStorageAdapter` com Omni e `IntegratedPositionScope`. |
| SCC (NeoForge) | Sim | Usa `SccFluidStorageAdapter` (fluido de XP não carrega componentes extras, compatível com a limitação do SCC). |
| Tom's Simple Storage | Incompatível | Permite vínculo, exibe mensagem de incompatibilidade de fluidos e pausa a função. |

## 6. Fluxo operacional, falhas e ciclo de vida

1. **Guarda de ciclo ([P10](../../UPGRADES.md#P10)):** abrir `FluidTransferGuard` antes de consultar/conectar a rede, impedindo drenar/reabastecer o tanque da própria mochila exposta via storage bus.
2. **Recuperação primeiro ([P09](../../UPGRADES.md#P09)):** se existir `XpFluidReservation` pendente (ex.: falha após drenar da rede antes de aplicar ao jogador ou ao reparar), recuperar primeiro mesmo com o upgrade desativado; `IN_FLIGHT` entra em quarentena e bloqueia novas operações, troca de vínculo e desvínculo.
3. **Envio de XP (Jogador → Rede/Tanque):**
   - Calcular pontos elegíveis respeitando `level` alvo e limite por tick (ou teto por clique manual).
   - Simular inserção na fonte primária (e secundária se houver sobra) antes de debitar XP do jogador; debitar apenas o equivalente inteiro em pontos efetivamente aceito (nunca descartar resto em mB).
4. **Retirada de XP / Mending (Rede/Tanque → Jogador):**
   - Calcular déficit exato de XP ou durabilidade danificada nos itens equipados/mãos com Mending.
   - Simular disponibilidade, extrair fluido real em múltiplos da taxa XP/mB, gravar reserva antes de aplicar ao jogador/item, aplicar efeito e limpar reserva. Sobra inesperada retorna à origem autorizada ou permanece em reserva.
5. **Desempenho ([P11](../../UPGRADES.md#P11)):** preservar o cooldown nativo do `XpPumpUpgradeWrapper` (sem varrer toda a rede a cada tick; consulta direcionada pelos fluidos elegíveis da tag de experiência).

## 7. Etapas de entrega e gates de validação

- [ ] Implementar `XpTransferPlanner` e testes unitários em `common` (conversão exata XP ↔ mB, arredondamento sem perda, prioridades, limites).
- [ ] Implementar `RemoteXpPumpService`, reserva e wrapper/container/aba nos três targets.
- [ ] Adicionar receita, tags, traduções EN-US/PT-BR e assets visuais [P07](../../UPGRADES.md#P07) via `export_upgrades.py`.
- [ ] Adicionar regressões automatizadas por target (incl. tanque exposto à própria rede, Mending, conversão de fluido, quarentena e incompatibilidade Tom's).
- [ ] **Validação manual em jogo ([P12](../../UPGRADES.md#P12)):** testar em single player e servidor dedicado nos cinco backends (AE2, RS, ID, SCC e pausa no Tom's), sem tanque local e com tanque local.

## 8. Decisões em aberto

1. **Fluido depositado na rede:** quando a rede já contém outro fluido da tag de experiência (ex.: `create_enchantment_industry:experience` ou `mob_grinding_utils:fluid_xp`), o XP Pump remoto deve sempre depositar `sophisticatedcore:xp_still` ou tentar combinar com o fluido de XP já presente na rede quando houver apenas um tipo?
2. **Limite por clique manual ("Guardar/Retirar tudo"):** manter um teto de segurança por clique (como o orçamento de lotes do Restock) para jogadores com centenas de níveis, evitando operações gigantescas em um único tick?
