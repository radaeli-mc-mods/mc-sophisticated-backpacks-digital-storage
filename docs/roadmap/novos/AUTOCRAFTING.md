# Autocraft sob demanda — plano de implementação

> **Tema:** [Novos Upgrades Exclusivos de Storage Digital](../NOVOS.md) · **Estado:** proposto (não implementado)

## 1. Objetivo e comportamento

Adicionar `remote_autocraft_upgrade` (namespace `sophisticated_backpacks_digital_storages_expansion`) e o contrato opcional de autocrafting para integrar a mochila aos sistemas de fabricação automática de redes digitais compatíveis (AE2 e Refined Storage; opcionalmente Integrated Crafting no futuro).

Modos complementares de uso (podendo ser entregues de forma incremental):
- **Modo 1 — Pedidos manuais na aba:** exibe os itens com padrão de autocrafting disponíveis na rede vinculada (com busca), permite escolher a quantidade (ex.: 1, 16, 64 ou valor livre) e submeter o trabalho de crafting diretamente às CPUs/Autocrafters da rede.
- **Modo 2 — Reabastecimento sob demanda (sinergia com Refill/Restock):** slots de filtro com **meta mínima + tamanho de lote**; se o estoque na rede ficar abaixo da meta (ou se um `RemoteRefillUpgradeWrapper` na mesma mochila não encontrar o item na rede), dispara automaticamente um pedido de autocrafting respeitando cooldown e impedindo pedidos duplicados enquanto já existir job ativo para aquele item.
- **Modo 3 — Subcomponentes no Remote Crafting (+ JEI):** quando faltar um ingrediente intermediário no `RemoteCraftingUpgrade`, se o jogador possuir `remote_autocraft_upgrade` vinculado à mesma rede (ou se a capacidade for ativada no Crafting), permitir solicitar o autocraft dos ingredientes faltantes.
- **Backends sem autocrafting:** Tom’s Simple Storage e SCC permitem vínculo ([P02](../../UPGRADES.md#P02)), exibem **“Esta rede não suporta autocrafting”** e pausam a função.

## 2. Premissas aplicáveis

[P01](../../UPGRADES.md#P01), [P02](../../UPGRADES.md#P02), [P03](../../UPGRADES.md#P03), [P04](../../UPGRADES.md#P04), [P06](../../UPGRADES.md#P06) *(com exceção explícita S2C se houver listagem de padrões/status na GUI)*, [P07](../../UPGRADES.md#P07), [P11](../../UPGRADES.md#P11) e [P12](../../UPGRADES.md#P12).

## 3. Estado atual, APIs verificadas e contratos propostos

- **Já existente no addon:**
  - Infraestrutura de adaptadores opcionais por capacidade (`FluidStorageAdapterRegistry`), resolução de rede/permissões em `Ae2StorageAdapter` e `RefinedStorageAdapter`, e o precedente de catálogo S2C paginado em 26.1.2.
- **Verificado nos JARs fixados:**
  - **AE2 (`19.2.18`):** `ICraftingService` expõe `getCraftables(AEKeyFilter)`, `isCraftable(AEKey)`, `getCraftingFor(AEKey)`, `beginCraftingCalculation(Level, ICraftingSimulationRequester, AEKey, long, CalculationStrategy)`, `submitJob(ICraftingPlan, ICraftingRequester, ICraftingCPU, boolean, IActionSource)`, `getCpus()`, `isRequesting(AEKey)` e `getRequestedAmount(AEKey)`.
  - **Refined Storage (`2.0.9`):** `AutocraftingNetworkComponent` estende `PreviewProvider` e `TaskStatusProvider`, e expõe `getOutputs()`, `getPatternsByOutput(ResourceKey)` e `ensureTask(ResourceKey, long, Actor, CancellationToken)` retornando `EnsureResult` (com suporte nativo a evitar tarefas duplicadas!).
- **Contratos novos propostos:**
  - `AutocraftingAdapter`, `AutocraftingAdapterRegistry`, `AutocraftingTarget` (isolados por backend):
    - `listCraftables(String query, int page, int pageSize)` (paginado no servidor)
    - `isCraftable(ItemIdentity)` / `isAlreadyCrafting(ItemIdentity)`
    - `requestCraft(ItemIdentity, long amount, ServerPlayer actor)` retornando `CraftRequestResult` (`SUBMITTED`, `ALREADY_RUNNING`, `NO_CPU_AVAILABLE`, `MISSING_INGREDIENTS`, `NO_PERMISSION`, `CALCULATION_BUSY`, `UNSUPPORTED`)
  - Em `common`: `AutocraftRateLimiter` e `AutocraftDeduplicationPolicy` (cooldown por item/upgrade, teto máximo de lote e prevenção de spam de cálculos assíncronos em ticks).

## 4. Arquitetura e implementação

- **Item e receita ([P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07)):**
  - `RemoteAutocraftUpgradeItem` estendendo `LinkedStorageUpgradeItem`, limite de 1 por mochila.
  - Como não há upgrade equivalente no Sophisticated base, a célula central da receita [P07](../../UPGRADES.md#P07) precisa de definição (ex.: `sophisticatedbackpacks:crafting_upgrade` ou `minecraft:crafter` em 1.21.1+ / bloco compatível em 1.20.1 — ver decisões em aberto).
- **Segurança e permissões ([P03](../../UPGRADES.md#P03), [P04](../../UPGRADES.md#P04)):**
  - **AE2:** exigir permissão nativa `SecurityPermissions.CRAFT` (ou validação equivalente do `IActionSource` do jogador), energia e alcance do Access Point; limitar cálculo simultâneo por jogador/upgrade (ex.: no máximo 1 `Future<ICraftingPlan>` ativo por upgrade, com timeout e cancelamento ao descarregar/fechar).
  - **RS:** exigir permissão nativa `CRAFT` / `AUTOCRAFTING` do `SecurityNetworkComponent` e `NetworkItemPlayerValidator` na posição real da mochila.
  - Nenhum job é submetido sem `ServerPlayer` válido no contexto (P04); nenhum objeto `Future`, `IGrid` ou `Task` é persistido em NBT/componentes (P11).
- **Networking (exceção controlada a [P06](../../UPGRADES.md#P06)):**
  - Ações de disparo e alteração de filtro podem usar o protocolo nativo do container Sophisticated.
  - Somente a lista paginada de padrões craftáveis e o resultado/motivo detalhado da prévia usam um payload S2C efêmero vinculado ao `containerId` aberto (idêntico à exceção aprovada para o catálogo de receitas do Crafting 26.1.2).
- **Compatibilidade multiloader:**
  - `1.20.1/forge`: conferir assinaturas de AE2 15.x (`ICraftingService`) e RS 1.12.x (`ICraftingManager`) — **atenção:** RS 1.x (Forge 1.20.1) tem API de autocrafting completamente diferente do RS 2.x (NeoForge 1.21.1/26.1.2), o que reforça isolar tudo atrás de `AutocraftingAdapter` por target!
  - `1.21.1/neoforge` e `26.1.2/neoforge`: AE2 19.x+ (`ICraftingService`) e RS 2.x (`AutocraftingNetworkComponent`).

## 5. Matriz de compatibilidade por backend

| Backend | Suporte | Observações |
| --- | --- | --- |
| AE2 | Sim | Cálculo assíncrono (`beginCraftingCalculation`) + `submitJob` com `IActionSource` do jogador; checa `isRequesting` antes de pedir novo lote. |
| Refined Storage | Sim | `AutocraftingNetworkComponent` (RS 2.x em 1.21.1/26.1.2) e `ICraftingManager` (RS 1.x em 1.20.1); checa tarefas ativas antes de disparar. |
| Integrated Dynamics + Tunnels | Fase futura (condicional a `integratedcrafting`) | Apenas se o addon opcional *Integrated Crafting* estiver presente; sem ele, informa incompatibilidade de autocrafting. |
| Tom's Simple Storage | Incompatível | Não possui sistema nativo de autocrafting; pausa e exibe mensagem clara. |
| SCC (NeoForge) | Incompatível | Não possui autocrafting nativo; pausa e exibe mensagem clara. |

## 6. Fluxo operacional, falhas e ciclo de vida

1. **Pedido manual:** jogador escolhe item craftável + quantidade → servidor valida menu/aba/wrapper/permissão → chama `AutocraftingTarget.requestCraft` → informa resultado objetivo (iniciado, faltam ingredientes, sem CPU livre, já em andamento, sem permissão).
2. **Pedido automático (se habilitado):** a cada cooldown longo (ex.: 40–100 ticks), verifica apenas os itens configurados nos filtros (consulta direcionada F06, nunca varre a rede toda); se `estoque < meta` e `!isAlreadyCrafting`, solicita 1 lote até o teto configurado.
3. **Falhas e proteção do servidor ([P11](../../UPGRADES.md#P11)):**
   - Cálculo AE2 que falha ou demora acima do limite (timeout curto) é cancelado e aplica backoff no item para não sobrecarregar a thread de cálculo do AE2.
   - Falta de ingredientes nunca fica tentando a cada tick: entra em backoff exponencial ou pausa até o próximo ciclo longo/ação do jogador.
   - Não gera reservas persistidas de itens no upgrade porque os itens são fabricados e depositados dentro da própria rede digital (o Refill/Restock passa a enxergá-los normalmente quando prontos).

## 7. Etapas de entrega e gates de validação

- [ ] Auditar assinaturas de autocrafting do AE2 15.x e RS 1.12.x no target Forge 1.20.1 (além dos JARs 1.21.1/26.1.2 já verificados).
- [ ] Implementar `AutocraftRateLimiter`, `AutocraftDeduplicationPolicy` e testes em `common`.
- [ ] Implementar `AutocraftingAdapterRegistry` + adaptadores AE2 e RS + incompatibilidade Tom's/SCC nos três targets.
- [ ] Implementar `RemoteAutocraftUpgradeItem`, wrapper, container, aba (busca paginada + pedidos + filtros automáticos) e receita.
- [ ] (Fase 2 opcional) Integrar gancho de autocraft-on-deficit com `RemoteRefillUpgrade` e `RemoteCraftingUpgrade`.
- [ ] **Validação manual em jogo ([P12](../../UPGRADES.md#P12)):** testar padrões simples e multi-nível, falta de CPU, falta de ingrediente, permissão negada, prevenção de jobs duplicados e desconexão durante cálculo AE2 em single player e servidor dedicado.

## 8. Decisões em aberto

1. **Formato do produto:** prefere lançar como **upgrade dedicado** (`remote_autocraft_upgrade`) que também potencializa Refill/Crafting quando instalado na mesma mochila, ou embutir a capacidade diretamente dentro dos upgrades *Remote Crafting* e *Remote Refill* existentes sem criar item novo?
2. **Automação vs. Manual na v1:** a primeira entrega deve focar apenas em **pedidos manuais + botão de autocraft para itens faltantes no Crafting**, ou já incluir o **modo automático (manter estoque mínimo via autocraft)** desde a v1?
3. **Ingrediente central da receita ([P07](../../UPGRADES.md#P07)):** qual item central usar para um upgrade que não tem equivalente no Sophisticated (ex.: `sophisticatedbackpacks:crafting_upgrade`, `minecraft:crafter` em 1.21.1+ / `minecraft:crafting_table` em 1.20.1, ou item próprio intermediário)?
