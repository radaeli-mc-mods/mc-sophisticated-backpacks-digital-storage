# Auto-Smelting remoto — plano de implementação

> **Plano oficial** · Promovido de [docs/roadmap/complementos/AUTO_SMELTING.md](../roadmap/complementos/AUTO_SMELTING.md) com as decisões aprovadas em 2026-12-04.

## 1. Objetivo e comportamento

Adicionar `remote_auto_smelting_upgrade` (namespace `sophisticated_backpacks_digital_storages_expansion`): o Auto-Smelting nativo do Sophisticated com combustível vindo da rede vinculada e produtos enviados a ela.

Decisões aprovadas:

- **Escopo:** somente Auto-Smelting (fornalha). Blasting e Smoking ficam fora.
- **Entrada:** itens a fundir vêm **somente da mochila**. A rede nunca fornece entrada.
- **Combustível:** o filtro nativo de combustível decide **o que** é puxado; o botão de lote da aba decide **quanto** (`1`, `8`, `16`, `32` ou `64`; padrão `8`). Sem filtro, qualquer combustível queimável serve, na ordem carvão, carvão vegetal, demais itens da tag `minecraft:coals`, itens com `coal`/`charcoal` no nome e então os outros.
- **Salvaguarda sem filtro:** uma puxada sem filtro ignora itens com durabilidade e pilhas com componentes/NBT próprios. Um filtro explícito remove essa restrição.

Comportamento:

- `CookingLogic`, filtros, progresso, XP acumulado, velocidade, configuração (`autoSmeltingUpgrade` do Sophisticated Backpacks) e cooldowns continuam nativos. Como no upgrade nativo, o filtro de entrada começa como lista de permissão vazia: é preciso configurá-lo para a mochila fornecer itens.
- **Saída ([P05](../UPGRADES.md#P05)):** **Rede primeiro** (padrão) ou **Mochila primeiro**; a sobra real segue ao outro destino e, sem espaço, volta ao slot de saída.
- **Reabastecimento:** só com o slot de combustível vazio e trabalho possível (item no slot de entrada cujo produto cabe na saída ou, em Rede primeiro, item fundível na mochila prestes a entrar). Em Mochila primeiro, a rede só é usada quando a mochila não tem combustível aprovado. O top-up nativo a partir da mochila continua valendo para o mesmo item, e o slot pode ser reabastecido enquanto o último item ainda cozinha.
- **Recipientes vazios** (ex.: balde de um balde de lava): rede, senão mochila, senão permanecem no slot de combustível.
- **Contexto ([P04](../UPGRADES.md#P04)):** mochila carregada usa o portador; mochila colocada usa o jogador real elegível mais próximo em até 3 blocos. Sem jogador, vínculo ou acesso, a parte remota pausa e a fundição nativa continua com a mochila.

## 2. Premissas aplicáveis

[P01](../UPGRADES.md#P01), [P02](../UPGRADES.md#P02), [P03](../UPGRADES.md#P03), [P04](../UPGRADES.md#P04), [P05](../UPGRADES.md#P05), [P06](../UPGRADES.md#P06), [P07](../UPGRADES.md#P07), [P08](../UPGRADES.md#P08), [P09](../UPGRADES.md#P09), [P10](../UPGRADES.md#P10), [P11](../UPGRADES.md#P11) e [P12](../UPGRADES.md#P12).

## 3. APIs verificadas nos JARs fixados

- `AutoCookingUpgradeWrapper`: `tryPushingOutput`, `tryPullingFuel` e `tryPullingInput` são privados. Por isso o wrapper remoto **estende** a classe, executa o roteamento remoto **antes** de `super.tick(...)` e deixa o nativo cuidar de todos os fallbacks locais.
- `CookingLogic`: slots `0` entrada, `1` combustível, `2` saída; `setStackInSlotWithoutValidation` (1.20.1: `setStackInSlot`) restaura um recipiente vazio no slot de combustível.
- Combustível: `ForgeHooks.getBurnTime` (1.20.1), `ItemStack.getBurnTime(RecipeType.SMELTING)` (1.21.1) e `getBurnTime(..., FuelValues)` via `WorldHelper.getFuelValues()` (26.1.2).
- 26.1.2: o construtor nativo exige `RecipePropertySet.FURNACE_INPUT`; slots de mochila e fornalha são acessados por `LocalItemAccess`, que fecha cada transação antes de chamar a rede.

## 4. Arquitetura

- **`common` (`cooking/RemoteCookingPlanner`):** lotes aceitos, ordem de preferência de combustível, tamanho do pedido (limitado por pilha e estoque) e decisão de reabastecer.
- **Item ([P06](../UPGRADES.md#P06), [P07](../UPGRADES.md#P07)):** `RemoteAutoSmeltingUpgradeItem` com `UpgradeType` próprio, um por mochila, conflito bidirecional com `SmeltingUpgradeItem` e `AutoSmeltingUpgradeItem`. Receita `sophisticatedcore:upgrade_next_tier` com `sophisticatedbackpacks:auto_smelting_upgrade` no centro, preservando slots e filtros.
- **Wrapper:** `RemoteAutoSmeltingUpgradeWrapper` persiste vínculo, prioridade, lote (`fuel_batch`) e custódia (`ItemDeliveryJournal`); filtros externos usam `TransferInputFilter`/`TransferOutputFilter`.
- **Serviço:** `RemoteAutoSmeltingService` — custódia, saída, recipiente vazio e combustível, nessa ordem.
- **Container e aba:** os nativos de auto-cooking, com prioridade, botão de lote, estado do vínculo e aviso de entrega pendente. Ações são validadas por `UpgradeOperationContext`.

## 5. Compatibilidade por backend

| Backend | Observações |
| --- | --- |
| AE2 | `EXTRACT` para combustível; `INSERT` para produtos e recipientes. |
| Refined Storage | Direitos independentes: só inserção ainda escoa a saída usando combustível local. |
| Tom's Simple Storage | Sem simulação pública de inserção; a saída é protegida por custódia e sobra. |
| Integrated Dynamics + Tunnels | Adaptador de itens posicionado existente. |
| SCC (NeoForge) | Itens e combustíveis pelo adaptador existente. |

## 6. Falhas, ciclo de vida e desempenho

- Custódia conhecida é resolvida antes de qualquer transferência nova (rede, mochila, jogador); entrega incerta fica em quarentena, sem repetição, e bloqueia troca de vínculo ([P09](../UPGRADES.md#P09)).
- `StorageTransferGuard` bloqueia entrada na mochila de origem durante inserções e saída durante extrações ([P10](../UPGRADES.md#P10)).
- Cooldowns ([P11](../UPGRADES.md#P11)): 60 ticks para saída/recipiente/custódia recusados, 100 sem combustível, 10 entre varreduras de entrada. Consultas de carvão e carvão vegetal são direcionadas antes da consulta geral.
- Remoção do upgrade segue o nativo para os slots internos; a custódia permanece no `ItemStack`.

## 7. Entrega e validação

- [x] `RemoteCookingPlanner` e testes em `common`.
- [x] Item, wrapper, container, aba, serviço, receita, tags, traduções e visuais [P07](../UPGRADES.md#P07) nos três targets.
- [ ] Regressões automatizadas — cobertura atual:
  - JUnit NeoForge 1.21.1 (`RemoteAutoSmeltingUpgradeTest`): receita preservando estado, conflito bidirecional, persistência de ajustes, saída parcial com sobra para a mochila, rede cheia, Mochila primeiro, retorno e permanência de balde vazio, quarentena bloqueando revínculo.
  - GameTests NeoForge 26.1.2 em redes reais (`auto_smelting` e `auto_smelting_backpack_first`): combustível da rede, saída por prioridade, conservação de itens e retorno de balde à rede nos cinco backends.
  - Ainda sem cobertura automatizada: permissões só-inserção/só-extração e remoção durante a fundição específicas deste upgrade; fluxo de puxada de combustível em Forge 1.20.1 e NeoForge 1.21.1.
- [ ] **Validação manual em jogo ([P12](../UPGRADES.md#P12)):** pendente (GUI, mochila vestida e colocada, single player, servidor dedicado e redes reais).

[Critérios comuns](../UPGRADES.md#P12) · [Voltar ao catálogo](../UPGRADES.md)

## Target NeoForge 26.3

P01–P12: o [porte 26.3](../PORT_26_3.md) preserva o comportamento desta função com AE2, Tom's e Integrated Dynamics; Refined Storage e SCC não têm versão 26.3. O tempo de queima vem de `WorldHelper.getFuelBurnTime`. Evidências e limites no registro do porte.
