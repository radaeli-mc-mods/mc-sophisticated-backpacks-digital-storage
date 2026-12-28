# Documentação

- [Media kit renderer](MEDIA_KIT.md) — local PNG generation, themes, manifests and endpoint asset preparation.

Player guides: [Linking upgrades](player/linking.md), [Filters and source priority](player/filters.md), and the [Upgrade catalog](player/upgrades.md). For the English and Brazilian Portuguese guides, see the [documentation](https://mods.radaeli.dev/en/mods/sophisticated-backpack-is-addon/).

- [PRD do MVP](PRD.md) — requisitos, conectividade e critérios de aceitação para depósitos de mochila em sistemas de storage digital.
- [Auditoria e correções Integrated Dynamics](relatorio-integrated-dynamics.md) — achados, commits, regressões e limites; documento interno.
- [Arquitetura implementada](ARCHITECTURE.md) — responsabilidades compartilhadas, contratos, proteções e estado atual da integração.
- [Planos dos upgrades universais](UPGRADES.md) — premissas aprovadas, contratos, sequência e critérios de validação dos upgrades.
- [Porte NeoForge 26.1.2](PORT_26_1_2.md) — decisões aprovadas, contratos transacionais e matriz automatizada.
- [Porte NeoForge 26.3](PORT_26_3.md) — escopo sem Refined Storage e SCC, mudanças da plataforma, casos de teste e evidências.
- [Base multiloader](MULTILOADER.md) — quatro targets, comandos, artefatos e limites de validação.
- [Linha visual dos upgrades remotos](design/UPGRADE_VISUALS.md) — guideline de sprites, cores por rede e animações de vínculo.

## Planos por upgrade

- [Deposit](upgrades/DEPOSIT.md) — consolidação do depósito manual existente.
- [Restock](upgrades/RESTOCK.md) — abastecimento manual da mochila pela rede.
- [Pickup](upgrades/PICKUP.md) — encaminhamento da coleta normal.
- [Magnet](upgrades/MAGNET.md) — coleta de drops próximos.
- [Refill](upgrades/REFILL.md) — reposição automática de slots do portador.
- [Feeding](upgrades/FEEDING.md) — alimentação automática do portador.
- [Alchemy](upgrades/ALCHEMY.md) — consumíveis condicionais para o portador.
- [Pump](upgrades/PUMP.md) — transferência de fluidos com suporte por capacidade.
- [XP Pump](upgrades/XP_PUMP.md) — transferência de experiência como fluido e reparo com Mending.
- [Auto-Smelting](upgrades/AUTO_SMELTING.md) — fundição na mochila com combustível e saída pela rede.
- [Crafting](upgrades/CRAFTING.md) — bancada com busca de ingredientes na rede e na mochila.
- [Remote Battery](upgrades/BATTERY.md) — recarga FE de equipamento, inventário e mochila com energia da rede e da bateria nativa.
- [Remote Terminal](upgrades/TERMINAL.md) — painel de busca e transferência da rede vinculada (Forge 1.20.1, NeoForge 1.21.1, 26.1.2 e 26.3).

- [SCC integration](integrations/SCC.md) — audited APIs, implementation phases and pending runtime matrix.
- [Plano de integração com Integrated Dynamics](integrations/INTEGRATED_DYNAMICS.md) — fundação, nove upgrades, gates por target e estado dos portes.
- [Integrated Dynamics — evidências da fase 0](integrations/INTEGRATED_DYNAMICS_PHASE_0.md) — dependências fixadas, auditoria e baseline anterior à implementação do backend.

- [Integrated Dynamics — evidências da fase 1](integrations/INTEGRATED_DYNAMICS_PHASE_1.md) — perfis, acesso, descoberta multipart, vínculo e persistência no piloto 1.21.1.

- [Integrated Dynamics — operações e apresentação da fase 2](integrations/INTEGRATED_DYNAMICS_PHASE_2.md) — contratos nativos de itens/fluidos, quinto estado visual e evidências do piloto.
- [Integrated Dynamics — porte Forge da fase 10](integrations/INTEGRATED_DYNAMICS_PHASE_10.md) — adaptadores 1.20.1, dependências fixadas, compilação e evidência histórica, complementadas pela auditoria atual.

- [Integrated Dynamics — port NeoForge 26.1.2](integrations/INTEGRATED_DYNAMICS_26_1_2.md)
- [Infinity Boosters (AE2 e RS)](integrations/INFINITY_BOOSTERS.md) — implementado, aguardando validação in-game: alcance ilimitado e entre dimensões via cards na rede (P01, P03, P11, P12).

## Roadmap de evolução (planos propostos)

- [Tema 1 — Complementos Sophisticated](roadmap/COMPLEMENTOS.md) — XP Pump, Tool Swapper, Stonecutter, Auto-Smelting e Battery remotos.
- [Tema 2 — Novos Upgrades de Storage Digital](roadmap/NOVOS.md) — Autocraft sob demanda, Remote Terminal, Remote Loadout e Remote Overflow Void.
- [Tema 3 — Qualidade de Vida (QoL) & Fluxo](roadmap/QOL.md) — Network Link Card, Keybinds, Auto Deposit/Restock com cotas, Diagnóstico de Conexão e suporte a EMI/REI.
