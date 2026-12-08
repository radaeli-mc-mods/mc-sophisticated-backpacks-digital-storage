# Roadmap — Tema 2: Novos Upgrades Exclusivos de Storage Digital

> **Estado:** proposta de planejamento (não implementado).  
> **Referências base:** [Premissas P01–P12](../UPGRADES.md) · [Arquitetura atual](../ARCHITECTURE.md) · [Base multiloader](../MULTILOADER.md) · [Porte 26.1.2](../PORT_26_1_2.md)

## Visão geral

Este tema agrupa **quatro upgrades originais** que não existem no Sophisticated Backpacks base e que exploram capacidades únicas de redes de armazenamento digital (autocrafting, busca global em rede, troca de kits/loadouts e descarte inteligente por cota de estoque). São as funcionalidades com maior potencial de diferenciar o addon como peça central de qualquer modpack.

> **Atenção arquitetural ([P06](../UPGRADES.md#P06)):** dois itens deste tema (`Remote Terminal` e a visualização de status/prévia do `Autocraft sob demanda`) exigem transmissão S2C paginada ou sob demanda de listas da rede para a aba da mochila — seguindo o precedente já aprovado pelo usuário em 26.1.2 para o catálogo de receitas do [Remote Crafting](../PORT_26_1_2.md). Cada plano explicita exatamente a fronteira de rede necessária e as alternativas sem canal próprio.

## Resumo das ideias e localização dos planos

| Função | ID proposto | Resumo de valor para o jogador | Backends compatíveis | Complexidade | Plano detalhado |
| --- | --- | --- | --- | --- | --- |
| Autocraft sob demanda | `remote_autocraft_upgrade` *(ou integração opcional com Refill/Crafting)* | Permite disparar pedidos de autocrafting da rede (AE2/RS) direto da mochila ou automaticamente quando faltar item no Refill / ingrediente no Crafting. | AE2, RS (e opcionalmente Integrated Crafting); Tom's e SCC incompatíveis | Alta (novo contrato de autocrafting) | [AUTOCRAFTING.md](novos/AUTOCRAFTING.md) |
| Remote Terminal / Quick Grid | `remote_terminal_upgrade` | Aba universal de pesquisa e transferência direta com a rede vinculada dentro da mochila, dispensando carregar um Wireless Terminal separado para cada mod. | Todos (AE2, RS, Tom's, ID, SCC) | Alta (UI virtualizada + sincronização S2C paginada) | [Plano oficial](../upgrades/TERMINAL.md) (implementado no NeoForge 1.21.1) |
| Remote Loadout / Kit Switcher | `remote_loadout_upgrade` | Salva de 2 a 4 perfis de equipamentos/hotbar (Mineração, Construção, Combate, Tech) e troca o kit inteiro contra a rede digital com 1 clique e custódia segura. | Todos (AE2, RS, Tom's, ID, SCC) | Média–Alta | [LOADOUT.md](novos/LOADOUT.md) |
| Remote Overflow Void | `remote_void_upgrade` | Descarta itens apenas quando a rede digital recusa por estar cheia ou quando o estoque da rede já ultrapassa uma cota configurada por item (ex.: > 4.096 cobblestone). | Todos (AE2, RS, Tom's, ID, SCC) | Baixa–Média | [OVERFLOW_VOID.md](novos/OVERFLOW_VOID.md) |

## Sinergias e dependências compartilhadas

- **Reuso imediato da base existente:**
  - `Remote Overflow Void` reutiliza consulta direcionada por identidade (`F06`), `StorageTarget`, `DestinationItemFilter` e interfaces nativas de `VoidUpgradeWrapper`.
  - `Remote Loadout` reutiliza `StorageTarget`, `StorageTransferGuard`, `CheckpointedDelivery` e `DeliveryJournal` para garantir conservação absoluta de armaduras e ferramentas encantadas.
- **Novas capacidades compartilhadas introduzidas por este tema:**
  - **Contrato de Autocrafting opcional (`AutocraftingAdapter` / `AutocraftingTarget`):** isola `ICraftingService` (AE2) e `AutocraftingNetworkComponent` (RS) nos adaptadores, permitindo que tanto um upgrade dedicado quanto futuros ganchos em *Remote Refill* e *Remote Crafting* consumam a mesma abstração.
  - **Canal S2C paginado de visão de rede (exceção controlada a [P06](../UPGRADES.md#P06)):** reaproveita o modelo do catálogo paginado de receitas do 26.1.2, enviando apenas a página filtrada visível enquanto a aba estiver aberta, nunca despejando a rede inteira sem paginação.
- **Ativos visuais ([P07](../UPGRADES.md#P07)):** como não existem ícones originais do Sophisticated para *Terminal*, *Autocraft* e *Loadout*, será necessário criar ícones originais em 16×16 compatíveis com a [linha visual dos upgrades remotos](../design/UPGRADE_VISUALS.md) (moldura de ardósia, quatro cantos + marca superior Menril, tela verde/escura e animações de vínculo).

## Sequência sugerida dentro do tema

1. **Remote Overflow Void** — entrega rápida, zero networking novo, resolve uma dor imediata de quem usa Remote Pickup/Magnet.
2. **Remote Loadout / Kit Switcher** — altíssimo diferencial prático usando apenas contratos já consolidados (`StorageTarget` + custódia P08/P09).
3. **Remote Terminal / Quick Grid** — consolida o protocolo S2C paginado e a UI de busca em rede.
4. **Autocraft sob demanda** — fecha o ciclo de automação avançada sobre AE2/RS (e pode reutilizar a UI de busca do Terminal e os ganchos do Refill/Crafting).
