# Remote Battery / Charger — plano de implementação

> **Tema:** [Complementos Sophisticated](../COMPLEMENTOS.md) · **Estado:** promovido para plano oficial em [docs/upgrades/BATTERY.md](../../upgrades/BATTERY.md) (decisões D1–D7 aprovadas em 2026-12-09: coexistência com o Battery nativo, sem slots da mochila, AE2 e SCC suportados, canal de energia do Integrated Dynamics, piso anti-apagão por configuração, aba enxuta e Curios fora da v1)

## 1. Objetivo e comportamento

Adicionar `remote_battery_upgrade` (namespace `sophisticated_backpacks_digital_storages_expansion`). Permite carregar itens compatíveis com Forge/NeoForge Energy (FE) — ferramentas elétricas, jetpacks, armaduras, escudos e itens dentro da mochila ou no inventário do portador — utilizando a energia da rede digital vinculada (ou da bateria local da mochila como fallback).

Comportamento previsto:
- **Alvos de recarga configuráveis (controles na aba):**
  - Slots dedicados de entrada/saída na aba (compatíveis com `BatteryUpgradeWrapper.INPUT_SLOT` / `OUTPUT_SLOT`).
  - Recarga passiva no inventário do portador (mão principal, mão secundária, armadura, hotbar e opcionalmente slots de Curios/Accessories quando presentes).
  - Recarga passiva de itens dentro da própria mochila.
  - Filtro de itens (permitir/bloquear quais itens podem ser carregados).
- **Prioridade ([P05](../../UPGRADES.md#P05)):** **Rede primeiro / Bateria local primeiro** (caso a mochila também possua buffer interno ou outra fonte compatível). Sem exigir que o upgrade ocupe slots de inventário da mochila como o *Battery Upgrade* tradicional (ou preservando a regra nativa — ver decisões em aberto).
- **Infraestrutura nativa ([P03](../../UPGRADES.md#P03)):** toda energia extraída respeita alcance wireless, dimensão, chunk carregado e permissões da rede vinculada, além de uma taxa máxima configurável por tick (FE/t) alinhada ao tier do upgrade.
- **Backends sem energia:** Tom’s Simple Storage e SCC permitem vínculo ([P02](../../UPGRADES.md#P02)), exibem **“Esta rede não suporta energia”** e pausam a função (mesma política do Pump para fluidos).

## 2. Premissas aplicáveis

[P01](../../UPGRADES.md#P01), [P02](../../UPGRADES.md#P02), [P03](../../UPGRADES.md#P03), [P04](../../UPGRADES.md#P04), [P05](../../UPGRADES.md#P05), [P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07), [P08](../../UPGRADES.md#P08), [P10](../../UPGRADES.md#P10), [P11](../../UPGRADES.md#P11) e [P12](../../UPGRADES.md#P12).

## 3. Estado atual, APIs verificadas e contratos propostos

- **Já existente no addon:**
  - Arquitetura de adaptadores opcionais paralelos (`FluidStorageAdapter` / `FluidStorageAdapterRegistry` / `FluidStorageConnection` / `FluidStorageTarget`) servindo de molde exato para uma nova capacidade opcional.
- **Verificado nos JARs fixados:**
  - **Sophisticated Core (`1.5.1.2341`):** `BatteryUpgradeWrapper` implementa `IRenderedBatteryUpgrade`, `IEnergyStorage`, `ITickableUpgrade`, `IStackableContentsUpgrade` e expõe `INPUT_SLOT` e `OUTPUT_SLOT`.
  - **Refined Storage (`2.0.9`):** `EnergyNetworkComponent` estende `NetworkComponent` e `EnergyProvider` (expõe energia FE da rede no `Controller`).
  - **AE2 (`19.2.18`):** `IEnergyService` estende `IEnergySource` com `extractAEPower(double, Actionable, PowerMultiplier)` e `injectPower(double, Actionable)`, além de `PowerUnit.AE` / `PowerUnit.FE` (`convertTo`). **Ressalva importante:** no AE2, redes ME consomem AE e tradicionalmente não expõem extração direta de AE→FE por blocos normais sem decisão de balanceamento; tecnicamente a API existe, mas precisa de confirmação explícita de design (e verificação de permissões/taxas).
  - **Integrated Dynamics + Tunnels:** possui canal nativo de energia (`EnergyChannel` / `PositionedAddonsNetworkIngredients` para `IngredientComponent.ENERGY`) no mesmo sistema de rede que já integramos em `IntegratedDynamicsStorageAdapter`.
- **Contratos novos propostos:**
  - `EnergyStorageAdapter`, `EnergyStorageAdapterRegistry`, `EnergyStorageConnection`, `EnergyStorageTarget` (contrato opcional isolado por backend, sem vazar classes de AE2/RS/ID para `common` ou cliente):
    - `simulateExtract(long maxFe)` / `extract(long maxFe)`
    - `simulateInsert(long maxFe)` / `insert(long maxFe)` (caso haja modo descarga/recarga mútua)
    - `isReachable()` e motivo detalhado de falha (`StorageConnection` reutilizado)
  - Em `common`: `EnergyTransferPlanner` (cálculo de distribuição de FE por tick entre alvos elegíveis respeitando taxa máxima e saldo disponível).
  - `EnergyTransferGuard` (equivalente ao `FluidTransferGuard` para impedir ciclos caso a mochila colocada exponha `IEnergyStorage` à mesma rede).

## 4. Arquitetura e implementação

- **Item, conflitos e receita ([P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07)):**
  - `RemoteBatteryUpgradeItem` estendendo `LinkedStorageUpgradeItem`, limite de 1 por mochila.
  - Conflito bidirecional com `BatteryUpgradeItem` nativo (ou coexistência opcional — ver decisões em aberto).
  - Receita padrão [P07](../../UPGRADES.md#P07) com `sophisticatedbackpacks:battery_upgrade` no centro.
- **Wrapper, Container e Aba:**
  - `RemoteBatteryUpgradeWrapper` implementa `ITickableUpgrade`, guarda alvos habilitados (armadura, mãos, inventário, mochila), filtro de itens, limite de FE/t e vínculo.
  - Não precisa armazenar buffer gigantesco interno (ou mantém apenas buffer mínimo transitório), evitando duplicar energia entre reinícios — toda transferência FE é síncrona: `simulateReceive` no item alvo → `extract` real da rede → `receiveEnergy` real no item alvo → eventual sobra devolvida à rede.
- **Compatibilidade multiloader:**
  - `1.20.1/forge`: `ForgeCapabilities.ENERGY` (`IEnergyStorage`).
  - `1.21.1/neoforge`: `Capabilities.EnergyStorage.ITEM` (`IEnergyStorage`).
  - `26.1.2/neoforge`: verificar a nova API de energia transacional (`TransferApi` / `EnergyHandler` do NeoForge 26.1.2) antes de implementar.

## 5. Matriz de compatibilidade por backend

| Backend | Suporte | Observações |
| --- | --- | --- |
| Refined Storage | Sim | Usa `EnergyNetworkComponent` nativo em FE, respeitando alcance do controller/transmissor e `NetworkItemPlayerValidator`. |
| Integrated Dynamics + Tunnels | Sim | Usa canal nativo de energia (`IngredientComponent.ENERGY`) via Omni e `IntegratedPositionScope`. |
| AE2 | Condicional (decisão de design) | Tecnicamente viável via `IEnergyService.extractAEPower` + `PowerUnit.AE.convertTo(PowerUnit.FE, ...)` com verificação de `isNetworkPowered()` e alcance do Access Point; confirmar se deve respeitar reserva mínima de energia da rede AE2 (ex.: nunca drenar abaixo de 20% para não desligar o ME). |
| Tom's Simple Storage | Incompatível | Exibe mensagem explícita e pausa a função. |
| SCC (NeoForge) | Incompatível | Exibe mensagem explícita e pausa a função. |

## 6. Fluxo operacional, falhas e ciclo de vida

1. Validar portador (`ServerPlayer`), habilitação, cooldown (ex.: a cada 5 ou 10 ticks para reduzir overhead por tick, multiplicando o orçamento de FE correspondente) e `EnergyTransferGuard`.
2. Coletar itens elegíveis na ordem: slots da aba → armadura/mãos → hotbar/inventário → mochila (filtrados e com `canReceive() == true`).
3. Para cada alvo, consultar `receiveEnergy(budget, true)` (simulação pura — [P08](../../UPGRADES.md#P08)).
4. Extrair da rede exatamente `min(aceitoSimulado, budgetRestante)` e entregar ao item com `receiveEnergy(extraido, false)`.
5. Se o item aceitar menos que o extraído (caso raro de capability instável), tentar devolver o excedente via `EnergyStorageTarget.insert`.
6. **Proteção da rede (anti-apagão):** opcionalmente preservar uma margem de segurança (ex.: não extrair se a energia armazenada na rede ficar abaixo de um piso mínimo), impedindo que recarregar um jetpack desligue toda a rede AE2/RS do jogador!

## 7. Etapas de entrega e gates de validação

- [ ] Definir e testar `EnergyTransferPlanner` em `common`.
- [ ] Implementar `EnergyStorageAdapterRegistry` e adaptadores RS, Integrated Dynamics (e AE2 se aprovado) + incompatibilidade explícita para Tom's e SCC.
- [ ] Implementar `EnergyTransferGuard`, `RemoteBatteryUpgradeItem`, wrapper, container e aba nos três targets.
- [ ] Adicionar receita, tags, traduções EN-US/PT-BR e assets visuais [P07](../../UPGRADES.md#P07).
- [ ] Testes automatizados: recarga de itens FE, limite FE/t, rede sem energia, margem anti-apagão, incompatibilidade Tom's/SCC e ausência de dependências opcionais.
- [ ] **Validação manual em jogo ([P12](../../UPGRADES.md#P12)):** testar carregamento de ferramentas/armaduras FE (ex.: Mekanism/Powah/Create/AE2) em single player e servidor dedicado.

## 8. Decisões em aberto

1. **Suporte a AE2:** devemos permitir extrair energia da rede AE2 (convertendo AE→FE com margem de segurança anti-apagão para nunca desligar a rede ME), ou restringir o Remote Battery apenas a backends com energia FE nativa (Refined Storage e Integrated Dynamics)?
2. **Consumo de slots de inventário da mochila:** o *Battery Upgrade* nativo do Sophisticated ocupa fisicamente uma coluna de slots da mochila para renderizar a bateria. O *Remote Battery* deve **não ocupar slots da mochila** (já que a energia fica na rede digital, assim como o Remote Pump dispensa o Tank Upgrade)?
3. **Recarga em slots de Curios/Accessories:** incluir suporte opcional para carregar itens equipados em Curios (1.20.1/1.21.1) / Accessories desde a v1 ou deixar como incremento posterior?
