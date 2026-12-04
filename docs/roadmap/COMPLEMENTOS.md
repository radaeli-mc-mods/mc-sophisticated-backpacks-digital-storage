# Roadmap — Tema 1: Complementos Sophisticated

> **Estado:** proposta de planejamento (não implementado).  
> **Referências base:** [Premissas P01–P12](../UPGRADES.md) · [Arquitetura atual](../ARCHITECTURE.md) · [Base multiloader](../MULTILOADER.md) · [Porte 26.1.2](../PORT_26_1_2.md)

## Visão geral

Este tema agrupa **cinco novos upgrades universais** que estendem upgrades nativos do Sophisticated Core e do Sophisticated Backpacks ainda sem equivalente remoto no addon. Todos preservam a filosofia de **um único item universal por função** ([P02](../UPGRADES.md#P02)), respeito rigoroso à infraestrutura nativa dos backends ([P03](../UPGRADES.md#P03)), identidade visual unificada ([P07](../UPGRADES.md#P07)) e segurança transacional/custódia ([P08](../UPGRADES.md#P08)–[P10](../UPGRADES.md#P10)).

## Resumo das ideias e localização dos planos

| Função | ID proposto | Resumo de valor para o jogador | Backends compatíveis | Complexidade | Plano detalhado |
| --- | --- | --- | --- | --- | --- |
| Remote XP Pump | `remote_xp_pump_upgrade` | Armazena XP do jogador como fluido na rede digital e usa o estoque remoto para manter níveis e reparar equipamentos com Mending sem precisar de Tank Upgrade na mochila. | AE2, RS, ID, SCC (Tom's incompatível com fluidos) | Baixa–Média (reusa `FluidStorageTarget`) | [docs/upgrades/XP_PUMP.md](../upgrades/XP_PUMP.md) *(promovido)* |
| Remote Tool Swapper | `remote_tool_swapper_upgrade` | Mantém o arsenal de ferramentas e armas na rede digital e troca a ferramenta na mão automaticamente ao mirar blocos/mobs ou por atalho, com custódia segura. | Todos (AE2, RS, Tom's, ID, SCC) | Média–Alta | [TOOL_SWAPPER.md](complementos/TOOL_SWAPPER.md) |
| Remote Stonecutter | `remote_stonecutter_upgrade` | Bancada de cortador de pedras remota que puxa e repõe automaticamente o bloco base a partir da rede digital e da mochila enquanto o jogador constrói. | Todos (AE2, RS, Tom's, ID, SCC) | Baixa–Média (reusa padrões do Crafting) | [STONECUTTER.md](complementos/STONECUTTER.md) |
| Remote Auto-Smelting | `remote_auto_smelting_upgrade` | Puxa combustível automaticamente da rede, funde itens filtrados da mochila em campo e envia os produtos prontos diretamente de volta à rede digital. | Todos (AE2, RS, Tom's, ID, SCC) | Média | [docs/upgrades/AUTO_SMELTING.md](../upgrades/AUTO_SMELTING.md) *(promovido)* |
| Remote Battery / Charger | `remote_battery_upgrade` | Carrega ferramentas elétricas, armaduras e itens FE no inventário ou na mochila usando energia da rede vinculada (respeitando alcance e permissões nativas). | RS, ID (Energy) e AE2 (sujeito a decisão de conversão AE→FE); Tom's e SCC incompatíveis | Alta (novo contrato de energia) | [BATTERY.md](complementos/BATTERY.md) |

## Sinergias e dependências compartilhadas

- **Reuso direto da base existente:**
  - `Remote XP Pump` reutiliza `FluidStorageAdapterRegistry`, `FluidStorageTarget`, `FluidTransferGuard`, `GuardedFluidHandler` e `SourcePriority` já consolidados no [Remote Pump](../upgrades/PUMP.md).
  - `Remote Tool Swapper`, `Remote Stonecutter` e `Remote Auto-Smelting` reutilizam `StorageAdapterRegistry`, `StorageTarget`, `UpgradeItemSources`, `LazySourceList`, `CheckpointedDelivery` e `StorageTransferGuard`.
- **Novo contrato opcional necessário:**
  - `Remote Battery` introduz `EnergyStorageAdapter` / `EnergyStorageTarget` (análogo ao par `FluidStorageAdapter` / `FluidStorageTarget`), mantendo classes de energia dos backends isoladas nos adaptadores ([P01](../UPGRADES.md#P01)).
- **Ativos visuais ([P07](../UPGRADES.md#P07)):** cada novo upgrade precisa do sprite base em `design/upgrade-refresh/originals/` para geração automática dos sprites vinculados (AE2, RS, Tom's, SCC, Integrated) e das faixas de animação nos três targets (`1.20.1/forge`, `1.21.1/neoforge` e `26.1.2/neoforge`).

## Sequência sugerida dentro do tema

1. **Remote XP Pump** — menor risco técnico e retorno imediato para jogadores mid/late-game; valida reaproveitamento de `FluidStorageTarget` fora do Pump.
2. **Remote Stonecutter** — rápido de entregar reaproveitando a ponte de reposição do Crafting.
3. **Remote Auto-Smelting** — fecha o ciclo de exploração/mineração (coleta → fundição → rede) com foco em custódia de saída e combustível.
4. **Remote Tool Swapper** — maior cuidado em segurança de itens únicos/encantados e heurística de seleção de ferramenta.
5. **Remote Battery** — fica por último por introduzir o contrato de energia nos adaptadores opcionais.
