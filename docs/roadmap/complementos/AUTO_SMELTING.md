# Remote Auto-Smelting — plano de implementação

> **Tema:** [Complementos Sophisticated](../COMPLEMENTOS.md) · **Estado:** promovido para plano oficial em [docs/upgrades/AUTO_SMELTING.md](../../upgrades/AUTO_SMELTING.md), que registra implementação e validação.

## 1. Objetivo e comportamento

Adicionar `remote_auto_smelting_upgrade` (namespace `sophisticated_backpacks_digital_storages_expansion`). Estende o *Auto-Smelting Upgrade* nativo do Sophisticated Core para integrar o ciclo de fundição à rede digital vinculada:
- **Abastecimento de combustível:** busca combustível elegível pelo filtro nativo de combustível na rede ou na mochila (conforme prioridade **Rede primeiro / Mochila primeiro**).
- **Entrada de fundição:** puxa itens fundíveis da mochila (padrão seguro — evita drenar a rede inteira sem controle) respeitando o filtro nativo de entrada.
- **Saída de fundição:** envia automaticamente o item fundido para o destino configurado pela prioridade (**Rede primeiro / Mochila primeiro**, padrão **Rede primeiro**), fechando o ciclo *coleta em campo → fundição na mochila → envio direto para a rede*.

Comportamento previsto:
- Reutiliza integralmente `CookingLogic`, filtros de entrada/combustível, barra de progresso, XP acumulado de fornalha e cooldowns nativos do `AutoCookingUpgradeWrapper`.
- Recipientes de combustível (ex.: balde vazio de balde de lava) seguem retorno seguro com custódia ([P08](../../UPGRADES.md#P08)/[P09](../../UPGRADES.md#P09)): devolve à rede se houver permissão de inserção, senão mochila, senão mantém no slot de combustível até haver espaço.
- **Contexto ([P04](../../UPGRADES.md#P04)):** mochila carregada usa o portador; mochila colocada usa o jogador real elegível mais próximo dentro do raio de 3 blocos (mesma regra de Magnet e Pump). Sem jogador válido, o componente remoto pausa, mas a fundição que já está em andamento nos slots internos continua normalmente usando apenas a mochila local.

## 2. Premissas aplicáveis

[P01](../../UPGRADES.md#P01), [P02](../../UPGRADES.md#P02), [P03](../../UPGRADES.md#P03), [P04](../../UPGRADES.md#P04), [P05](../../UPGRADES.md#P05), [P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07), [P08](../../UPGRADES.md#P08), [P09](../../UPGRADES.md#P09), [P10](../../UPGRADES.md#P10), [P11](../../UPGRADES.md#P11) e [P12](../../UPGRADES.md#P12).

## 3. Estado atual, APIs verificadas e contratos propostos

- **Já existente no addon:**
  - `StorageTarget` com `INSERT` / `EXTRACT` separados, `StorageTransferGuard` (entrada e saída), `ItemDelivery`, `CheckpointedDelivery`, `ConsumptionRecovery` (referência para retorno de balde vazio) e resolução de jogador em mochila colocada (usada no `PumpService` / `RemoteMagnetService`).
- **Verificado nos JARs fixados (`sophisticatedcore-1.21.1-1.5.1.2341.jar`):**
  - `AutoCookingUpgradeWrapper<W, U, R>` implementa `ITickableUpgrade` e `ICookingUpgrade<R>`.
  - Expõe `getCookingLogic()`, `getInputFilterLogic()`, `getFuelFilterLogic()`, `onBeforeRemoved()`, `setEnabled(boolean)`.
  - `AutoSmeltingUpgradeItem`, `AutoBlastingUpgradeItem` e `AutoSmokingUpgradeItem` implementam `IAutoCookingUpgradeItem`.
- **Contratos novos propostos:**
  - Em `common`: `RemoteCookingPlanner` (planejamento de puxada de combustível sem excesso e roteamento de saída entre primário/secundário com sobra real).
  - Por target: `RemoteAutoSmeltingService` (integração entre os 3 slots do `CookingLogic` — entrada, combustível e saída — e `StorageTarget` + inventário da mochila).

## 4. Arquitetura e implementação

- **Item, conflitos e receita ([P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07)):**
  - `RemoteAutoSmeltingUpgradeItem` com `UpgradeType` próprio e `ManuallyLinkedUpgrade`; conflito bidirecional com `SmeltingUpgradeItem` e `AutoSmeltingUpgradeItem` nativos (permitindo coexistir com outros upgrades diferentes).
  - Receita padrão [P07](../../UPGRADES.md#P07) com `sophisticatedbackpacks:auto_smelting_upgrade` no centro, preservando os slots internos e filtros na conversão (`upgrade_next_tier`).
- **Wrapper, Container e Aba:**
  - Estender `AutoCookingUpgradeWrapper` (ou compor `CookingLogic<SmeltingRecipe>` dentro da hierarquia de wrapper vinculado — confirmar na implementação qual gera menos fricção com `CookingUpgradeContainer` e `AutoCookingUpgradeTab`).
  - Persistir vínculo, prioridade (`SourcePriority`) e reserva de saída/combustível em trânsito (`DeliveryJournal`).
  - Aba preserva os dois filtros nativos (Entrada e Combustível), os 3 slots de fornalha e o progresso visual, adicionando prioridade e resumo de vínculo no rodapé.
- **Desempenho ([P11](../../UPGRADES.md#P11)):**
  - Só consultar a rede quando o slot de combustível precisar de reabastecimento (e apenas se houver item fundível no slot de entrada) ou quando o slot de saída tiver produto pronto para escoar.
  - Aplicar cooldown entre tentativas remotas quando a rede estiver cheia ou sem combustível, evitando consultas em todos os ticks.
- **Compatibilidade multiloader:**
  - `1.20.1/forge`: `AbstractFurnaceBlockEntity.isFuel`, `RecipeType.SMELTING`, NBT.
  - `1.21.1/neoforge`: `FuelValues` / `ItemStack.getBurnTime(RecipeType.SMELTING)` e `DataComponent`.
  - `26.1.2/neoforge`: `FuelValues` do `Level`, `LocalItemAccess` transacional para os slots da mochila antes de interagir com o backend remoto.

## 5. Matriz de compatibilidade por backend

| Backend | Suporte | Observações |
| --- | --- | --- |
| AE2 | Sim | `EXTRACT` para combustível, `INSERT` para saída e retorno de balde vazio. |
| Refined Storage | Sim | Valida `EXTRACT` e `INSERT` independentemente; se o jogador só tiver `INSERT`, ainda escoa saída usando combustível local. |
| Tom's Simple Storage | Sim | Sem simulação pública de inserção; saída só é removida do slot após confirmação ou protegida por custódia + retorno ao slot de saída/mochila. |
| Integrated Dynamics + Tunnels | Sim | Usa `IngredientChannelPositioned` + `IntegratedPositionScope`. |
| SCC (NeoForge) | Sim | Compatível com itens fundidos e combustíveis padrão. |

## 6. Fluxo operacional, falhas e ciclo de vida

1. **Recuperação de custódia primeiro ([P09](../../UPGRADES.md#P09)):** se houver item extraído/drenado pendente em custódia (saída ou combustível), resolver antes de nova transferência remota.
2. **Escoamento da saída (Output Slot → Rede/Mochila):**
   - Quando há item no slot de saída e cooldown remoto liberado, abre `StorageTransferGuard` (entrada).
   - Extrai do slot de saída, grava checkpoint na custódia e oferece ao destino primário (Rede primeiro) e eventual sobra ao secundário (Mochila); sobra final retorna ao slot de saída da fornalha.
3. **Abastecimento de entrada (Mochila → Input Slot):**
   - Mantém o fluxo nativo do `AutoCookingUpgradeWrapper` (puxa somente da mochila local para o slot de entrada).
4. **Abastecimento de combustível (Rede/Mochila → Fuel Slot):**
   - Dispara apenas quando o slot de entrada possui item fundível, o slot de combustível está vazio ou abaixo de uma quantidade segura, e o filtro de combustível aprova.
   - Abre `StorageTransferGuard` (saída), faz busca seletiva de combustíveis aprovados pelo filtro (limitada a 1 unidade ou pequeno lote configurável, evitando puxar 64 carvões à toa) e move para o slot de combustível.
5. **Remoção do upgrade (`onBeforeRemoved`):** preserva comportamento nativo de devolver itens dos slots internos e conserva qualquer custódia pendente no `ItemStack` do upgrade.

## 7. Etapas de entrega e gates de validação

- [ ] Implementar `RemoteCookingPlanner` e testes em `common`.
- [ ] Auditar a melhor estratégia de herança/composição de `AutoCookingUpgradeWrapper` nos três targets.
- [ ] Implementar item, wrapper, container, aba, serviço, receita e tags nos três targets.
- [ ] Adicionar assets visuais [P07](../../UPGRADES.md#P07) e traduções EN-US/PT-BR.
- [ ] Regressões automatizadas: combustível da rede + saída para rede, balde de lava devolvido à rede/mochila, rede cheia fazendo fallback para mochila, permissão só-inserção/só-extração, proteção contra ciclo e remoção durante fundição.
- [ ] **Validação manual em jogo ([P12](../../UPGRADES.md#P12)):** testar fundição em movimento (mochila vestida) e parada (mochila colocada) nos cinco backends.

## 8. Decisões em aberto

1. **Escopo de receitas:** começar apenas com **Remote Auto-Smelting** (fornalha universal) ou incluir no mesmo plano um seletor de modo (Smelting / Blasting / Smoking) ou upgrades separados para Blasting e Smoking? - R: Somente com Auto Smelting.
2. **Origem dos itens de entrada:** manter a entrada puxando **somente da mochila** (mais seguro e intuitivo: você coleta minérios e o upgrade funde e guarda) ou oferecer também um toggle opcional para puxar itens brutos da rede (risco de drenar estoques da base)? - R: Somente da mochila.
3. **Tamanho do lote de combustível puxado da rede:** puxar 1 unidade por vez conforme a queima acaba (mais econômico) ou até 8/16 unidades para reduzir consultas à rede? - R: Vamos filtrar o que vai ser puxado e qual a quantidade. Se nao houver nenhum filtro, 8 unidades por vez de qualquer burnable fuel, priorizando as variacoes de coal.
