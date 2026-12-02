# Remote Stonecutter — plano de implementação

> **Tema:** [Complementos Sophisticated](../COMPLEMENTOS.md) · **Estado:** proposto (não implementado)

## 1. Objetivo e comportamento

Adicionar `remote_stonecutter_upgrade` (namespace `sophisticated_backpacks_digital_storages_expansion`). Estende o *Stonecutter Upgrade* nativo do Sophisticated Core para buscar e repor automaticamente o bloco de entrada a partir da rede digital vinculada e da mochila enquanto o jogador produz escadas, lajes, muros, tijolos e variantes decorativas.

Comportamento previsto:
- **Fluxo nativo preservado:** mantém o slot de entrada, a grade de receitas do cortador de pedras, o slot de resultado e a persistência da receita selecionada.
- **Reabastecimento automático após craft (`Refill`):** quando o jogador retira o resultado do cortador de pedras e o slot de entrada se esgota (ou cai abaixo de 1 stack no Shift+Clique), o upgrade busca automaticamente mais unidades idênticas do bloco de entrada respeitando a prioridade configurada (**Rede primeiro / Mochila primeiro**).
- **Busca rápida de material (opcional na aba):** botão **Buscar material** (ou preenchimento pelo último bloco/receita selecionada) que puxa até 1 stack do bloco da receita ativa diretamente da rede/mochila para o slot de entrada, mesmo se o slot estiver vazio.
- **Integração com visualizador de receitas:** compatível com o clique de receita do JEI (e futuramente EMI/REI via [RECIPE_VIEWERS.md](../qol/RECIPE_VIEWERS.md)) quando o bloco de entrada não está na mochila mas existe na rede vinculada.
- **Contexto ([P04](../../UPGRADES.md#P04)):** operação exclusivamente síncrona acionada pela GUI aberta no servidor (mochila carregada ou colocada).

## 2. Premissas aplicáveis

[P01](../../UPGRADES.md#P01), [P02](../../UPGRADES.md#P02), [P03](../../UPGRADES.md#P03), [P04](../../UPGRADES.md#P04), [P05](../../UPGRADES.md#P05), [P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07), [P08](../../UPGRADES.md#P08), [P10](../../UPGRADES.md#P10), [P11](../../UPGRADES.md#P11) e [P12](../../UPGRADES.md#P12).

## 3. Estado atual, APIs verificadas e contratos propostos

- **Já existente no addon:**
  - Arquitetura completa do [Remote Crafting](../../upgrades/CRAFTING.md): `UpgradeItemSources`, `LazySourceList`, `UpgradeOperationContext`, `StorageTransferGuard`, `PriorityLinkedStorageUpgradeContainer` e `ManuallyLinkedUpgrade`.
  - Padrão de conversão com preservação de estado via `sophisticatedcore:upgrade_next_tier` (usado no `remote_crafting_upgrade`).
- **Verificado nos JARs fixados (`sophisticatedcore-1.21.1-1.5.1.2341.jar`):**
  - Classes nativas presentes: `StonecutterUpgradeItem`, `StonecutterUpgradeItem$Wrapper`, `StonecutterUpgradeContainer`, `StonecutterUpgradeTab`, `StonecutterRecipeContainer` e `StonecutterRecipeControl`.
  - O wrapper guarda o inventário de 1 slot de entrada e a receita de `StonecutterRecipe` selecionada.
- **Contratos novos propostos:**
  - Em `common`: `SingleSlotRefillPlanner` (cálculo determinístico da quantidade faltante para completar o slot de entrada até o limite da stack, dividindo extração entre primário e secundário).
  - Por target: `RemoteStonecutterService` (consulta direcionada por identidade do bloco de entrada — aproveitando F06 — e extração segura com recuperação de sobra).

## 4. Arquitetura e implementação

- **Item, conflitos e receita ([P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07)):**
  - `RemoteStonecutterUpgradeItem` estende `StonecutterUpgradeItem` (ou base equivalente) e implementa `ManuallyLinkedUpgrade`, exatamente como `RemoteCraftingUpgradeItem` estende a bancada nativa.
  - Conflito bidirecional com `StonecutterUpgradeItem` nativo; limite de 1 por mochila.
  - Receita 3×3 padrão [P07](../../UPGRADES.md#P07) com `sophisticatedbackpacks:stonecutter_upgrade` no centro usando `sophisticatedcore:upgrade_next_tier` para preservar o bloco no slot e a receita selecionada.
- **Wrapper, Container e Aba:**
  - `RemoteStonecutterUpgradeWrapper` persiste vínculo, prioridade (`SourcePriority`) e toggle de auto-reabastecimento (`refillInput`, padrão ligado).
  - `RemoteStonecutterUpgradeContainer` intercepta o callback de retirada do slot de resultado (`onTake`) no servidor: após o consumo nativo, se `refillInput` estiver ativo e o slot de entrada precisar de reposição, solicita ao `RemoteStonecutterService` a reposição do item consumido.
  - `RemoteStonecutterUpgradeTab` preserva `StonecutterRecipeControl` e acrescenta o toggle de reposição, o botão de prioridade e o resumo de vínculo abaixo do controle nativo, ajustando a altura automaticamente.
- **Compatibilidade multiloader:**
  - `1.20.1/forge`: `RecipeType.STONECUTTING`, `StonecutterRecipe` e NBT.
  - `1.21.1/neoforge`: `RecipeHolder<StonecutterRecipe>` e `DataComponent`.
  - `26.1.2/neoforge`: `SelectableRecipe.SingleInputSet` / `RecipeMap` do servidor (verificar mudanças da API de stonecutter no 26.1.2 antes de codar) e `LocalItemAccess` transacional para extração local antes da rede.

## 5. Matriz de compatibilidade por backend

| Backend | Suporte | Observações |
| --- | --- | --- |
| AE2 | Sim | Consulta direcionada (`F06`) pelo bloco de entrada; requer `EXTRACT`. |
| Refined Storage | Sim | Consulta direcionada e extração nativa via `ItemResource`. |
| Tom's Simple Storage | Sim | Consulta estimada e extração real por `pullStack`; sobra devolvida à origem/mochila. |
| Integrated Dynamics + Tunnels | Sim | Consulta direcionada no `IngredientChannelPositioned` dentro de `IntegratedPositionScope`. |
| SCC (NeoForge) | Sim | Extração nativa de blocos comuns/com suporte a descompressão virtual quando aplicável. |

## 6. Fluxo operacional, falhas e ciclo de vida

1. Jogador retira resultado (clique simples ou Shift+Clique) ou aciona o botão de reabastecer o slot de entrada.
2. Servidor valida menu aberto, aba ativa, wrapper instalado e habilitado ([P04](../../UPGRADES.md#P04)).
3. Abre `StorageTransferGuard` de saída para impedir que a rede extraia da própria mochila ([P10](../../UPGRADES.md#P10)).
4. Consulta direcionada pelo `ItemStack` de entrada (sem enumerar a rede inteira — [P11](../../UPGRADES.md#P11)) na fonte primária e, apenas para o déficit, na secundária.
5. Insere no slot de entrada e dispara a atualização da lista de receitas do `StonecutterRecipeContainer` (atenção ao mesmo bug de cache de matriz que existiu no Crafting — invalidar antes de recalcular).
6. Qualquer sobra retorna à origem autorizada, depois mochila, depois inventário do jogador ([P08](../../UPGRADES.md#P08)). Operação síncrona sem reserva duradoura fora de falhas incertas.

## 7. Etapas de entrega e gates de validação

- [ ] Implementar `SingleSlotRefillPlanner` e testes unitários em `common`.
- [ ] Conferir assinaturas de `StonecutterUpgradeContainer` / `StonecutterRecipeContainer` nos três targets (`1.20.1`, `1.21.1`, `26.1.2`).
- [ ] Implementar item, wrapper, container, aba, serviço e receita `upgrade_next_tier` nos três targets.
- [ ] Adicionar assets visuais [P07](../../UPGRADES.md#P07) e traduções EN-US/PT-BR.
- [ ] Testes automatizados: conversão preservando slot/receita, reposição após clique único e Shift+Clique, prioridade Rede/Mochila, rede offline com fallback local e proteção contra ciclo.
- [ ] **Validação manual em jogo ([P12](../../UPGRADES.md#P12)):** testar nos cinco backends em single player e servidor dedicado, inclusive com mochila colocada.

## 8. Decisões em aberto

1. **Shift+Clique no resultado:** quando o jogador dá Shift+Clique para fabricar 1 stack inteiro de lajes/escadas, o upgrade deve repor apenas 1 stack no slot de entrada *após* o craft (comportamento simples e previsível) ou preencher múltiplas vezes dentro do mesmo Shift+Clique?
2. **Devolver sobras à rede:** vale adicionar um pequeno botão auxiliar "Guardar entrada na rede" na aba do Stonecutter ou manter a aba minimalista (apenas reposição + prioridade + vínculo)?
