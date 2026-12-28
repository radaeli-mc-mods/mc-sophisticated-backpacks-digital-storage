# Remote Battery / Carregador remoto — plano de implementação

> **Plano oficial** · Promovido de [docs/roadmap/complementos/BATTERY.md](../roadmap/complementos/BATTERY.md) com as decisões D1–D7 aprovadas em 2026-12-09 e a D8 pedida pelo usuário em 2026-12-14.

## 1. Objetivo e comportamento

Adicionar `remote_battery_upgrade` (namespace `sophisticated_backpacks_digital_storages_expansion`). O upgrade carrega itens com capacidade de energia FE do portador usando a energia da rede vinculada (primeiro a guardada no armazenamento da rede, depois a energia própria da rede) e, como fonte secundária, a bateria nativa da própria mochila (Battery Upgrade do Sophisticated), quando instalada.

Decisões aprovadas (2026-12-09):

- **D1 — Coexistência com o Battery nativo:** não há conflito com `BatteryUpgradeItem`. A bateria nativa, exposta por `IStorageWrapper.getEnergyStorage()`, é a fonte local da prioridade [P05](../UPGRADES.md#P05). Sem bateria nativa, só a rede é usada.
- **D2 — Sem slots da mochila:** o Remote Battery não ocupa colunas do inventário nem renderiza bateria; não guarda energia própria.
- **D3 — AE2 suportado:** a energia própria da rede sai por `IEnergyService.extractAEPower`, convertendo 1 AE = 2 FE, com o piso de reserva da D5. Com Applied Flux, o FE guardado no armazenamento ME vem antes (D8).
- **D4 — Integrated Dynamics pelo canal de energia da rede:** `IngredientComponent.ENERGY` via `NetworkHelpers.getIngredientNetwork`, o mesmo modelo dos adaptadores de itens e fluidos. Esse canal agrega as interfaces de energia do Integrated Tunnels e as baterias da rede. Pela D8, tudo isso é energia armazenada, sem piso: o ID não tem energia de rede separada das baterias. O canal conta FE (RF) na razão 1:1, sem conversão.
- **D5 — Piso anti-apagão por configuração:** configuração de servidor `remoteBattery.networkReserveRatio` (padrão `0.2`, faixa `0.0`–`1.0`). A extração nunca deixa a energia armazenada da rede abaixo dessa fração da capacidade. Sem controle na GUI.
- **D6 — Aba enxuta:** três alternâncias nativas 16×16 (equipamento, inventário do jogador, itens da mochila), o controle de prioridade, o status de vínculo e um rótulo de estado com largura limitada e tooltip. Sem lista de filtro de itens e sem slots de entrada/saída; os slots dedicados continuam sendo do Battery nativo.
- **D7 — Curios/Accessories fora da v1:** incremento futuro, sem dependência opcional nova nesta entrega.
- **D8 — Energia armazenada antes da energia da rede (2026-12-14):** cada rede expõe duas fontes, consultadas nesta ordem: a energia guardada no armazenamento da rede (células, discos, blocos de armazenamento e armazenamento externo que o backend agrega), sem piso de reserva, e depois a energia própria da rede (AE2 grid, controller do RS, SCC), com o piso da D5. A bateria local continua posicionada pela prioridade [P05](../UPGRADES.md#P05): em **Rede primeiro** vem depois das duas fontes da rede; em **Mochila primeiro**, antes delas.

Comportamento:

- **Alvos (alternâncias na aba):**
  - **Equipamento** (padrão ligado): mão principal, mão secundária e armadura.
  - **Inventário** (padrão ligado): hotbar e inventário principal do jogador.
  - **Mochila** (padrão desligado): itens dentro da própria mochila.
- Ordem de recarga: equipamento → inventário → mochila. Itens com `count > 1` são ignorados (a energia por componente seria aplicada à pilha inteira) e itens de mochila do Sophisticated nunca são alvos, para não recarregar baterias de mochila com a própria energia.
- **Taxa:** a mesma regra do Battery nativo sem multiplicador de pilha: `maxInputOutput × linhas de slots da mochila` FE/t ([P11](../UPGRADES.md#P11)). O upgrade age a cada 10 ticks com orçamento de 10 ticks.
- **Prioridade ([P05](../UPGRADES.md#P05)):** **Rede primeiro / Mochila primeiro** (padrão **Rede primeiro**). O secundário só cobre o déficit real do orçamento. Dentro da rede, a energia armazenada sempre vem antes da energia própria da rede (D8).
- **Contexto ([P04](../UPGRADES.md#P04)):** age somente no portador (`ServerPlayer` real, vivo, não espectador, não `FakePlayer`). Mochila colocada pausa.
- **Backend sem energia:** Tom’s Simple Storage permite vínculo ([P02](../UPGRADES.md#P02)), exibe **“Esta rede não suporta energia.”** e pausa toda a função, mesmo com bateria local (mesma política do [Remote Pump](PUMP.md)).

## 2. Premissas aplicáveis

[P01](../UPGRADES.md#P01), [P02](../UPGRADES.md#P02), [P03](../UPGRADES.md#P03), [P04](../UPGRADES.md#P04), [P05](../UPGRADES.md#P05), [P06](../UPGRADES.md#P06), [P07](../UPGRADES.md#P07), [P08](../UPGRADES.md#P08), [P10](../UPGRADES.md#P10), [P11](../UPGRADES.md#P11) e [P12](../UPGRADES.md#P12).

[P09](../UPGRADES.md#P09) não se aplica: a energia é extraída na medida exata aceita pela simulação do item e entregue na mesma chamada, sem reserva persistida. A sobra só existe quando uma capacidade de item aceita menos do que simulou; ela volta à origem quando a API permite (ver §5) e, caso contrário, é registrada em log e descartada.

## 3. APIs verificadas nos JARs fixados

- **Sophisticated Core:** `BatteryUpgradeWrapper` (`IEnergyStorage` em 1.20.1/1.21.1, `transfer.energy.EnergyHandler` em 26.1.2), `BatteryUpgradeConfig.maxInputOutput`, `IStorageWrapper.getEnergyStorage()` e `BackpackBlockEntity.getExternalEnergyStorage(Direction)`.
- **Refined Storage 2.0.9 / 3.2.1:** `EnergyNetworkComponent` (`getStored`, `getCapacity`, `extract(long)`). Não há simulação nem inserção: a simulação usa `getStored()` e a sobra não pode voltar à rede.
- **Refined Storage 1.12.4 (Forge):** `INetwork.getEnergyStorage()` devolve `IEnergyStorage` do Forge, com simulação e inserção.
- **AE2:** `IEnergyService` (`isNetworkPowered`, `getStoredPower`, `getMaxStoredPower`, `injectPower`) e `IEnergySource.extractAEPower(double, Actionable, PowerMultiplier)`.
- **SCC 1.5.3 / 1.6.5 (NeoForge):** `SccNetwork.drawPower(NetworkView, long, simulate)`, `NetworkView.powerStored()`, `powerCapacity()` e `giveEnergy(long, simulate)`. O SCC é compatível; o plano proposto o marcava como incompatível por engano.
- **Integrated Dynamics:** `IEnergyNetwork extends IPositionedAddonsNetworkIngredients<Long, Boolean>` e `IngredientComponent.ENERGY`. As baterias entram como posições do canal (`EnergyBatteryNetworkElement.onNetworkAddition`), e `getMaxQuantity` é a soma das capacidades. Diagnóstico de 2026-12-14 em rede real: com uma bateria a 100.000 de 1.000.000 FE, o piso de 20% (200.000 FE) zerava a energia disponível; por isso o ID não entregava energia.
- **Applied Flux (`appflux`, opcional):** o FE é uma chave AE2, `FluxKey.of(EnergyType.FE)`, no `MEStorage` do grid (`getStorageService().getInventory()`), com `extract`/`insert` simulados e reais. Cobre células FE e barramentos de armazenamento em blocos externos de energia. Versões fixadas: 1.20 1.3.7 (Forge), 1.21 2.1.5 e 26.1 1.0.1.
- **Refined Types (`refinedtypes`, opcional):** o FE é o recurso RS `EnergyResource.ENERGY_RESOURCE` no `StorageNetworkComponent`, com `extract`/`insert` simulados e reais. Cobre discos, blocos de armazenamento de energia e armazenamento externo. Versões fixadas: 1.21.1 0.3.2 e 26.1.2 1.0.3. Não existe para o RS 1.12.4 (Forge 1.20.1).
- **Tom’s Simple Storage:** sem API de energia.

## 4. Arquitetura

- **`common` (`energy/EnergyTransferPlanner`):** cálculo puro de orçamento por operação, energia disponível acima do piso de reserva, conversão AE ↔ FE e divisão de um orçamento entre fontes por prioridade.
- **Contrato opcional de energia (por target, em `storage`):** `EnergyStorageAdapter`, `EnergyStorageAdapterRegistry`, `EnergyStorageConnection` (estado explícito, com `UNSUPPORTED_ENERGY`) e `EnergyStorageTarget` (`isReachable`; energia própria da rede: `stored`, `capacity`, `extract(long, simulate)`, `insert(long, simulate)` opcional; energia armazenada: `extractStored` e `insertStored`, opcionais). Classes de backend ficam isoladas nos adaptadores ([P01](../UPGRADES.md#P01)).
- **Guard ([P10](../UPGRADES.md#P10)):** `EnergyTransferGuard`, `GuardedEnergyStorage` e `BackpackEnergyCapabilityMixin` bloqueiam a capacidade externa de energia da mochila durante a operação, para a rede não retirar energia da própria bateria local e devolvê-la como se fosse da rede.
- **Item ([P06](../UPGRADES.md#P06), [P07](../UPGRADES.md#P07)):** `RemoteBatteryUpgradeItem` estende `LinkedStorageUpgradeItem`, limite 1 por mochila, sem conflito com o Battery nativo. Receita `minecraft:crafting_shaped` no padrão [P07](../UPGRADES.md#P07) com `sophisticatedbackpacks:battery_upgrade` no centro (receita simples, para não copiar a energia guardada no Battery consumido).
- **Wrapper, container e aba:** `RemoteBatteryUpgradeWrapper` (`PriorityLinkedStorageUpgradeWrapper`, `ITickableUpgrade`), `RemoteBatteryUpgradeContainer` (alternâncias sincronizadas pelo canal nativo do container) e `RemoteBatteryUpgradeTab` no molde da aba do XP Pump.
- **Serviço:** `RemoteBatteryService` aplica contexto, guard, prioridade e entrega por item: simula a recepção no item, extrai exatamente o aceito de cada fonte e entrega. A rede gera duas fontes, `StoredSource` (energia armazenada, sem piso) e `NetworkSource` (energia própria, com piso).
- **Addons opcionais:** `AppliedFluxEnergyAccess` e `RefinedTypesEnergyAccess` concentram as classes dos addons e só são chamados quando `ModList` indica o mod carregado. Os addons entram como dependências só de compilação (Modrinth em 1.20.1/1.21.1, manifesto auditado com SHA-256 em 26.1.2) e nunca no JAR.
- **Diferenças por target:** Forge 1.20.1 usa `ForgeCapabilities.ENERGY`, NBT nas alternâncias, `ForgeConfigSpec` e o mixin em `getCapability`; não tem SCC. NeoForge 26.1.2 usa `EnergyHandler` transacional: `EnergyCell` abre uma transação raiz por chamada (simular = não confirmar), `GuardedEnergyHandler` protege `getExternalEnergyHandler`, e os itens do jogador e da mochila são carregados por `ItemAccess.forPlayerSlot` / `forHandlerIndex`, que gravam o componente de volta no slot.

## 5. Matriz de compatibilidade

| Backend | Suporte | Observações |
| --- | --- | --- |
| AE2 | Sim | Access point, alcance, dimensão e `isNetworkPowered`. Com Applied Flux, FE das células e do armazenamento externo primeiro. Sobra devolvida ao armazenamento ME ou por `injectPower`. |
| Refined Storage | Sim | Controller, segurança `EXTRACT` e `NetworkItemPlayerValidator`. Com Refined Types (1.21.1 e 26.1.2), FE dos discos, blocos e armazenamento externo primeiro, com devolução de sobra. Sem devolução ao controller no RS 2.x/3.x; no 1.12.4 por `receiveEnergy`. |
| Integrated Dynamics + Tunnels | Sim | Omni revalidada por `IntegratedDynamicsAccessPolicy`. Baterias e interfaces de energia são energia armazenada, sem piso. Sobra devolvida ao canal. |
| SCC (NeoForge) | Sim | Antena, cobertura e direito `TAKE`. Sobra devolvida por `giveEnergy`. |
| Tom’s Simple Storage | Incompatível | Vínculo permitido; mensagem explícita e função pausada. |

## 6. Fluxo por operação

1. Validar instalação, habilitação, cooldown e portador; sem portador válido, pausar.
2. Abrir `EnergyTransferGuard` para o UUID de conteúdo da mochila.
3. Conectar a rede (`EnergyStorageAdapterRegistry`); com `UNSUPPORTED_ENERGY`, pausar sem usar a bateria local.
4. Calcular o orçamento da operação e a energia disponível de cada fonte (energia armazenada da rede inteira; energia própria da rede acima do piso; bateria local inteira).
5. Para cada alvo elegível, simular `receiveEnergy`, extrair das fontes na ordem da prioridade somente o aceito e entregar com `receiveEnergy` real. Sobra volta à fonte quando a API permite.
6. Persistir itens da mochila alterados com `setStackInSlot` para acionar o salvamento nativo (1.20.1/1.21.1); em 26.1.2 o `ItemAccess` do slot já grava o item.

## 7. Validação e aceitação

- [x] Testes unitários `common` (`EnergyTransferPlannerTest`, 4 testes).
- [x] Testes por target em NeoForge 1.21.1 e 26.1.2 (`RemoteBatteryUpgradeTest`, 10 testes cada): receita e tag, coexistência com o Battery nativo, um Remote Battery por mochila, persistência das alternâncias e da prioridade, ordem de fontes com piso de reserva, energia armazenada antes da energia da rede e sem piso, orçamento, Backpack first com Battery nativo real, devolução de sobra, elegibilidade, Tom’s pausado e guard.
- [x] GameTests em rede ID real nos três targets (`energystoredbattery`): bateria abaixo do piso, extração simulada e real e devolução de sobra.
- [x] GameTest 26.1.2 em rede RS real com Refined Types (`battery_stored_refinedstorage`, perfil `rs`): bloco de armazenamento de energia extraído e reabastecido.
- [ ] Forge 1.20.1 sem JUnit dedicado (o source set de teste do Forge só inclui `StorageOperationTest`); coberto por compilação, `check` (GameTests do perfil padrão, `verifyForgeResources`, `verifyForgeProductionJar`) e `verify-jar.mjs`.
- [ ] Applied Flux sem GameTest: exige a biblioteca `glodium`, que não está nos perfis de teste; coberto só por compilação contra os JARs fixados. Refined Types em 1.21.1 também só por compilação.
- [ ] **Validação manual em jogo ([P12](../UPGRADES.md#P12)):** GUI nos três targets, recarga com Mekanism/Powah/Create/AE2, células FE do Applied Flux e do Refined Types, baterias ID, piso de reserva, prioridade com Battery nativo, Tom’s pausado, single player e servidor dedicado.

[Critérios comuns](../UPGRADES.md#P12) · [Voltar ao catálogo](../UPGRADES.md)

## Target NeoForge 26.3

P01–P12: o [porte 26.3](../PORT_26_3.md) preserva o comportamento desta função com AE2, Tom's e Integrated Dynamics; Refined Storage e SCC não têm versão 26.3. Sem Applied Flux e Refined Types para 26.3: no AE2 a energia vem só da rede, com a reserva configurada; no Integrated Dynamics, das baterias. Tom's responde que não tem energia. GameTests novos: `battery_network_ae2`, `battery_stored_integrateddynamics` e `battery_unsupported_toms_storage`. Evidências e limites no registro do porte.
