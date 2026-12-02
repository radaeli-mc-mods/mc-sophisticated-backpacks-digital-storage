# Remote Tool Swapper — plano de implementação

> **Tema:** [Complementos Sophisticated](../COMPLEMENTOS.md) · **Estado:** proposto (não implementado)

## 1. Objetivo e comportamento

Adicionar `remote_tool_swapper_upgrade` (namespace `sophisticated_backpacks_digital_storages_expansion`). Permite manter o arsenal de ferramentas, armas e utilitários (picaretas Fortune/Silk Touch, pá, machado, enxada, tesoura, chaves/wrenches de mods) armazenado na rede digital vinculada e trocá-los automaticamente com a mão principal do jogador quando ele clica em um bloco, ataca uma entidade ou aciona a tecla nativa de troca de ferramenta do Sophisticated Backpacks.

Comportamento previsto:
- **Modos nativos preservados:** reutiliza `ToolSwapMode` (`ANY`, `ONLY_TOOLS`, `NO_SWAP`), `shouldSwapWeapon` e o filtro de 9 slots do Tool Swapper avançado (permitir/bloquear ferramentas elegíveis).
- **Prioridade ([P05](../../UPGRADES.md#P05)):** **Rede primeiro / Mochila primeiro** (padrão **Rede primeiro**) para buscar a melhor ferramenta e para guardar a ferramenta substituída.
- **Segurança absoluta de itens únicos:** uma troca só começa se houver destino validado e com permissão de inserção para receber a ferramenta que está na mão do jogador (rede ou mochila, conforme prioridade) **e** permissão de extração para puxar a nova ferramenta. Se a ferramenta atual não puder ser guardada com segurança, a troca é abortada sem mutar a mão.
- **Contexto ([P04](../../UPGRADES.md#P04)):** atua exclusivamente no portador (`ServerPlayer` válido) em mochila carregada/equipada; nunca executa para mochila colocada.

## 2. Premissas aplicáveis

[P01](../../UPGRADES.md#P01), [P02](../../UPGRADES.md#P02), [P03](../../UPGRADES.md#P03), [P04](../../UPGRADES.md#P04), [P05](../../UPGRADES.md#P05), [P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07), [P08](../../UPGRADES.md#P08), [P09](../../UPGRADES.md#P09), [P10](../../UPGRADES.md#P10), [P11](../../UPGRADES.md#P11) e [P12](../../UPGRADES.md#P12).

## 3. Estado atual, APIs verificadas e contratos propostos

- **Já existente no addon:**
  - `StorageTarget` com autorização independente de `INSERT` e `EXTRACT` (`StorageOperation`), preservação completa de componentes/NBT (`StoredItemAmount`), `StorageTransferGuard` (entrada e saída), `ItemDelivery` / `CheckpointedDelivery` e `LazySourceList`.
  - `PriorityLinkedStorageUpgradeWrapper` e controles compartilhados de prioridade e vínculo.
- **Verificado nos JARs fixados (`sophisticatedbackpacks-1.21.1-3.26.3.2158.jar`):**
  - `ToolSwapperUpgradeWrapper` implementa quatro interfaces nativas do Sophisticated Backpacks: `IBlockClickResponseUpgrade`, `IAttackEntityResponseUpgrade`, `IBlockToolSwapUpgrade` e `IEntityToolSwapUpgrade`.
  - Métodos públicos confirmados: `onBlockClick(Player, BlockPos)`, `onAttackEntity(Player)`, `onBlockInteract(Level, BlockPos, BlockState, Player)`, `onEntityInteract(Level, Entity, Player)`, `canProcessBlockInteract()`, `canProcessEntityInteract()`, `getFilterLogic()`, `shouldSwapWeapon()`, `getToolSwapMode()`.
  - `ToolSwapperUpgradeItem` declara `UPGRADE_CONFLICT_DEFINITIONS` e `shouldSwapToolOnKeyPress()`.
- **Contratos novos propostos:**
  - Em `common`: `ToolSwapCandidatePlanner` (avaliação determinística de candidatos entre fonte primária/secundária, desempate entre rede e mochila sem misturar responsabilidades de Minecraft).
  - Por target: `RemoteToolSwapperService` (pontuação de velocidade de mineração/dano/eficiência para o bloco ou entidade alvo, execução transacional em duas etapas com custódia persistida da ferramenta em trânsito).

## 4. Arquitetura e implementação

- **Item, conflitos e receita ([P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07)):**
  - `RemoteToolSwapperUpgradeItem` estende `LinkedStorageUpgradeItem`, limite de 1 por mochila, conflito bidirecional com `ToolSwapperUpgradeItem` básico e avançado.
  - Receita padrão [P07](../../UPGRADES.md#P07) usando `sophisticatedbackpacks:advanced_tool_swapper_upgrade` no centro.
- **Wrapper, Container e Aba:**
  - `RemoteToolSwapperUpgradeWrapper` estende `PriorityLinkedStorageUpgradeWrapper` e implementa as quatro interfaces nativas (`IBlockClickResponseUpgrade`, `IAttackEntityResponseUpgrade`, `IBlockToolSwapUpgrade`, `IEntityToolSwapUpgrade`), reutilizando o fluxo nativo de eventos e keybind do Sophisticated Backpacks sem precisar de networking próprio.
  - Aba reutiliza os botões nativos de `ToolSwapperUpgradeTab` (modo de troca de ferramenta, troca de arma, filtro avançado) + botão de prioridade + resumo de vínculo.
- **Seleção de ferramenta sem varredura cara ([P11](../../UPGRADES.md#P11)):**
  - Filtrar candidatos do snapshot apenas por itens não empilháveis (ou itens que satisfaçam predicados de ferramenta/arma/interação) e pelo filtro nativo do upgrade.
  - Em **Mochila primeiro**, avaliar a mochila antes de consultar a rede; se a mochila já tem uma ferramenta melhor que a mão, evita consultar o snapshot remoto (mesmo princípio `LazySourceList` da auditoria F06).
  - Aplicar cooldown curto por jogador/upgrade (ex.: 4–5 ticks) para evitar múltiplas trocas consecutivas quando o cliente dispara cliques rápidos no mesmo bloco.
- **Compatibilidade multiloader:**
  - `1.20.1/forge`: compatibilidade com `ItemStack.getDestroySpeed`, `ToolAction`, atributos de ataque e NBT.
  - `1.21.1/neoforge`: `ItemAbility`, `DataComponents.TOOL` e atributos modernos.
  - `26.1.2/neoforge`: transações locais via `LocalItemAccess` + custódia explícita antes de mutar a mão principal e a rede remota.

## 5. Matriz de compatibilidade por backend

| Backend | Suporte | Observações |
| --- | --- | --- |
| AE2 | Sim | Requer `EXTRACT` para retirar a nova ferramenta e `INSERT` para guardar a antiga (quando a rede for o destino de guarda). Preserva todos os encantamentos/componentes via `AEItemKey`. |
| Refined Storage | Sim | Valida `INSERT`/`EXTRACT` separadamente; preserva componentes via `ItemResource`. |
| Tom's Simple Storage | Sim | Consulta via `NetworkInventory`; como não há simulação pública de inserção, validar espaço/fallback local na mochila antes de extrair a nova ferramenta. |
| Integrated Dynamics + Tunnels | Sim | Usa `IngredientChannelPositioned` + `IntegratedPositionScope`. |
| SCC (NeoForge) | Sim | Atenção especial: conferir se o SCC preserva integralmente componentes/encantamentos de ferramentas; caso o SCC tenha restrição de componentes (ver [SCC.md](../../integrations/SCC.md)), recusar guardar ferramentas com componentes incompatíveis na rede SCC e usar fallback local. |

## 6. Fluxo operacional, falhas e ciclo de vida

1. Validar portador (`ServerPlayer`), instalação, habilitação, cooldown e ausência de custódia pendente ([P09](../../UPGRADES.md#P09)).
2. Verificar se a ferramenta atual na mão principal já é elegível/ótima ou se deve ser trocada (respeitando `ToolSwapMode` e `shouldSwapWeapon`).
3. Abrir `StorageTransferGuard` (entrada + saída) para evitar que a rede leia/escreva na própria mochila.
4. Selecionar melhor ferramenta candidata na fonte primária (e secundária se não houver candidata adequada).
5. **Ordem segura de troca (zero perda de ferramenta encantada):**
   - **Passo A:** se a ferramenta candidata vier da rede, **extrair primeiro** a ferramenta nova e registrar em custódia (`ToolSwapReservation`) antes de remover a ferramenta da mão.
   - **Passo B:** colocar a ferramenta nova na mão principal e tentar guardar a ferramenta antiga no destino escolhido (rede ou mochila) com `CheckpointedDelivery`; se a rede recusar por espaço/permissão no instante real, aplicar fallback automático para a mochila e, em último caso, inventário do jogador (nunca dropar no chão nem descartar).
   - **Passo C:** se ocorrer exceção com resultado desconhecido ao guardar a ferramenta antiga, marcar `IN_FLIGHT`/quarentena conforme [P08](../../UPGRADES.md#P08)/[P09](../../UPGRADES.md#P09) e pausar novas trocas até resolução.

## 7. Etapas de entrega e gates de validação

- [ ] Implementar `ToolSwapCandidatePlanner` e testes unitários em `common`.
- [ ] Implementar `RemoteToolSwapperService`, custódia de troca e wrapper/container/aba nos três targets.
- [ ] Verificar preservação de componentes/encantamentos nos cinco backends (incluindo restrição de componentes do SCC).
- [ ] Adicionar receita, tags, traduções EN-US/PT-BR e assets visuais [P07](../../UPGRADES.md#P07).
- [ ] Regressões automatizadas: troca com sucesso, rede cheia com fallback para mochila, permissão só-extração sem inserção, proteção contra ciclo, ferramenta encantada/renomeada/danificada e bloqueio em quarentena.
- [ ] **Validação manual em jogo ([P12](../../UPGRADES.md#P12)):** mineração de pedra/terra/madeira, ataque a mob, interação de bloco/entidade e atalho de teclado do Tool Swapper em single player e servidor dedicado.

## 8. Decisões em aberto

1. **Destino da ferramenta antiga:** a ferramenta que sai da mão deve sempre ir para o **mesmo lado** de onde a nova veio (mantendo a rede limpa/organizada), ou seguir estritamente a prioridade configurada (**Rede primeiro / Mochila primeiro**)?
2. **Troca quando a mão está segurando item não-ferramenta (ex.: blocos ou tochas):** manter 100% o comportamento do `ToolSwapMode` nativo (`ANY` troca qualquer item; `ONLY_TOOLS` só troca se já estiver segurando uma ferramenta)?
3. **Empate entre Silk Touch e Fortune:** em caso de duas picaretas igualmente rápidas na rede, adotar critério determinístico (ex.: filtro do upgrade > ordem do backend) ou oferecer alguma preferência explícita?
