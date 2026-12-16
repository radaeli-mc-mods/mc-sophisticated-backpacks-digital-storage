# Roadmap — Tema 3: Qualidade de Vida (QoL) & Fluxo

> **Estado:** proposta de planejamento (não implementado).  
> **Referências base:** [Premissas P01–P12](../UPGRADES.md) · [Arquitetura atual](../ARCHITECTURE.md) · [Base multiloader](../MULTILOADER.md) · [Porte 26.1.2](../PORT_26_1_2.md)

## Visão geral

Este tema concentra **cinco melhorias transversais** que elevam diretamente a ergonomia dos **9 upgrades já existentes** (e de todos os futuros upgrades dos temas [Complementos](COMPLEMENTOS.md) e [Novos](NOVOS.md)). O foco é eliminar atritos repetitivos do dia a dia (vincular vários upgrades um por um, abrir GUI toda vez para depositar/abastecer, diagnosticar perda de alcance, compatibilidade com EMI/REI) sem quebrar compatibilidade de saves nem comprometer a simplicidade de uso.

## Resumo das ideias e localização dos planos

| Melhoria | Tipo | Resumo de valor para o jogador | Backends compatíveis | Complexidade | Plano detalhado |
| --- | --- | --- | --- | --- | --- |
| Network Link Card (Vínculo em Lote) | Item utilitário (`network_link_card`) | Salva um endpoint de rede uma única vez e aplica o vínculo em lote a todos os upgrades remotos de uma mochila ou na grade de crafting, ideal ao trocar de base ou migrar de rede. | Todos (AE2, RS, Tom's, ID, SCC) | Baixa | [LINK_CARD.md](qol/LINK_CARD.md) |
| Keybinds para Ações Rápidas | Atalhos client → servidor | Teclas opcionais (desvinculadas por padrão) para Depósito Rápido, Abastecimento Rápido e abertura direta do Remote Crafting sem abrir abas manualmente. | Todos (AE2, RS, Tom's, ID, SCC) | Baixa–Média | [KEYBINDS.md](qol/KEYBINDS.md) |
| Modo Automático e Cotas no Deposit / Restock | Evolução de upgrades existentes | Acrescenta modo automático opcional (ao fechar a mochila ou em cooldown) e cotas de estoque mínimo/máximo ao Remote Deposit e Remote Restock. | Todos (AE2, RS, Tom's, ID, SCC) | Média | [AUTO_DEPOSIT_RESTOCK.md](qol/AUTO_DEPOSIT_RESTOCK.md) |
| Diagnóstico de Conexão na GUI + Alerta de Sinal | Feedback visual & HUD opcional | Indicador de status ao vivo nas abas (*Conectado / Fora de alcance / Sem energia / Chunk descarregado*) e aviso único opcional na action bar ao perder o sinal wireless. | Todos (AE2, RS, Tom's, ID, SCC) | Média | [CONNECTION_DIAGNOSTICS.md](qol/CONNECTION_DIAGNOSTICS.md) (Implementada (v1) — aguardando validação in-game) |
| Suporte a EMI e REI no Remote Crafting | Integração opcional client-side | Implementa adaptadores opcionais de **EMI** e **REI** sobre a abstração `RecipeViewerAdapter` já preparada no `common` durante o trabalho do JEI. | Todos (via Remote Crafting) | Baixa–Média | [RECIPE_VIEWERS.md](qol/RECIPE_VIEWERS.md) |

## Sinergias e dependências compartilhadas

- **Alto impacto com baixo risco:**
  - `Network Link Card` reutiliza diretamente `EndpointLinkHandler`, `EndpointBinding`, `ManuallyLinkedUpgrade` e `canChangeBinding` (que já protege reservas pendentes de [P09](../UPGRADES.md#P09)).
  - `Suporte a EMI e REI` reutiliza `RecipeViewerAdapter`, `RecipeViewerIntegrationRegistry`, `RecipeTransferRequest`, `CraftingFillEngine` e a preferência `manualControls` (`AUTO`/`SHOW`/`HIDE`) já implementados.
- **Exceções pontuais de networking a formalizar ([P06](../UPGRADES.md#P06)):**
  - `Keybinds` precisa de 1 payload C2S mínimo (apenas enum da ação) porque o jogador aciona a tecla **com a mochila fechada** (fora de um `BackpackContainer` aberto).
  - `Diagnóstico de Conexão` precisa de 1 payload S2C mínimo já para o indicador da aba: o canal nativo do Sophisticated só leva C2S nos três cores (auditado em 2026-12-16). O alerta fora da GUI (fase 2) acrescenta um segundo payload S2C. Ver [plano](qol/CONNECTION_DIAGNOSTICS.md) (v1 implementada nos três targets, aguardando validação in-game; exceção D3 aprovada em 2026-12-16).
- **Preservação total de dados ([P11](../UPGRADES.md#P11)):** todos os ajustes de `Deposit` e `Restock` mantêm valores padrão idênticos ao comportamento atual (manual, sem cotas restritivas) para que upgrades já existentes em mundos salvos continuem operando exatamente como hoje até que o jogador habilite as novas opções.

## Sequência sugerida dentro do tema

1. **Network Link Card** — entrega mais rápida, resolve imediatamente a dor de vincular múltiplos upgrades.
2. **Suporte a EMI e REI** — amplia compatibilidade com modpacks aproveitando a abstração já pronta.
3. **Diagnóstico de Conexão na GUI (+ Alerta de Sinal)** — melhora clareza e reduz relatos falsos de bug quando o jogador está fora de alcance ou sem energia.
4. **Keybinds para Ações Rápidas** — agiliza o ciclo de campo de Deposit, Restock e Crafting.
5. **Modo Automático e Cotas no Deposit / Restock** — evolui os dois upgrades manuais com controles opcionais seguros.
