# Remote Terminal — plano de implementação

> **Plano oficial** · Promovido de [docs/roadmap/novos/TERMINAL.md](../roadmap/novos/TERMINAL.md) em 2026-12-07 com as decisões do usuário sobre interface, estado inicial e custo de leitura. **Estado:** implementado nos três targets (Forge 1.20.1, NeoForge 1.21.1 e 26.1.2); validação manual em jogo pendente somente no NeoForge 1.21.1; Forge 1.20.1 e NeoForge 26.1.2 pendentes.

## 1. Objetivo e comportamento

Adicionar `remote_terminal_upgrade` (namespace `sophisticated_backpacks_digital_storages_expansion`): um terminal universal dentro da GUI da mochila para pesquisar, ver quantidades e transferir itens avulsos entre a rede vinculada e o jogador ou a mochila, sem um Wireless Terminal por mod de armazenamento.

Decisões do usuário (2026-12-07):
- **Painel expandido próprio, não a aba pequena padrão:** aberto, o terminal ocupa um painel preso à borda direita da GUI e alinhado ao topo dela. A altura máxima é a da GUI e cresce com as linhas da mochila; cada linha de armazenamento adiciona uma linha de grade. Posição, tamanho, espaçamentos e alinhamentos vêm de `TerminalLayout`, em `common`.
- **Deslocamento da mochila:** se faltar espaço à direita, a GUI da mochila é deslocada para a esquerda apenas o necessário, sem cobrir a coluna de upgrades. Se ainda faltar, a grade perde colunas (9 a 5).
- **Fechado por padrão:** ao abrir a mochila, o terminal começa fechado mesmo que tenha sido a última aba aberta. A mochila abre centralizada; o jogador clica no botão da aba para abrir o painel.
- **Altura conforme o conteúdo (2026-12-08):** o painel só ocupa as linhas que a lista da rede precisa, entre 3 linhas e a altura máxima. A conta usa o total da rede, não o resultado da busca, para o painel não mudar de tamanho durante a digitação. As abas abaixo do painel voltam a ficar acessíveis quando ele encolhe.
- **Shift+clique configurável (2026-12-08):** além do destino da grade da rede, dois botões persistidos escolhem o destino do Shift+clique em stacks da mochila (inventário ou rede) e em itens do inventário (mochila ou rede). Substitui a decisão 3 da seção 8.
- **Arquitetura semelhante aos terminais nativos:** lista completa ao abrir a aba, depois apenas diferenças; busca e ordenação no cliente. Isso substitui a proposta anterior de página filtrada no servidor (seção 4).

Comportamento:
- **Disposição:** cabeçalho nativo da aba; linha de busca com largura total; barra de ferramentas com ordenação e sentido à esquerda e o grupo de Shift+clique à direita; grade com barra de rolagem; rodapé com indicador de vínculo, nome da rede e contagem.
- **Controles:**
  - Busca por nome, `@mod` e `#tag`; todos os termos precisam corresponder. Dica *Buscar… @mod #tag* enquanto vazia; clique direito limpa; Enter e Esc devolvem o teclado à mochila. O texto é mantido enquanto a mesma tela estiver aberta, inclusive ao fechar e reabrir a aba.
  - Ordenação por quantidade, nome ou mod, com ícones nativos do Sophisticated.
  - Sentido crescente/decrescente; trocar o critério volta ao sentido padrão dele.
  - Grupo de Shift+clique, marcado por uma seta: rede → inventário/mochila; mochila → inventário/rede; inventário → mochila/rede. O rosto do botão mostra o destino com os ícones nativos de jogador e mochila; a rede é o próprio upgrade em escala reduzida, sem textura nova ([P07](../UPGRADES.md#P07)). O tooltip nomeia a origem e o destino.
  - Ordenação, sentido e os três destinos ficam no item; o texto da busca não é salvo.
- **Grade:**
  - Contagem compacta de até quatro caracteres (`1.2k`, `45k`, `1.4M`), arredondada para baixo e reduzida se não couber no slot.
  - Quantidade exata no tooltip.
  - Barra de rolagem com o sprite do inventário criativo; roda do mouse rola uma linha (Shift: uma página) e o polegar pode ser arrastado.
- **Rodapé:** ponto de status (verde conectado, âmbar conectando ou somente depósito, vermelho offline/desativado, cinza sem vínculo), nome da rede truncado com tooltip de dimensão e coordenadas, e o número de tipos listados (ou `N de M` com busca).
- **Interações:**
  - Clique esquerdo: retira até uma stack para o cursor.
  - Clique direito: retira meia stack (arredondada para cima).
  - Shift + clique: envia até uma stack ao destino configurado. O tooltip do item lembra os cliques e o destino atual.
  - Clique com item no cursor: deposita a stack; clique direito deposita uma unidade.
  - Shift + clique em slot da mochila ou do inventário do jogador: com a aba aberta e o destino **Rede**, envia o stack à rede; a sobra (rede cheia) fica no slot. Sem sessão, sem conexão ou sem permissão `INSERT`, vale o roteamento nativo, e a seta do grupo fica âmbar com o motivo no tooltip. Com a aba fechada ou destinos padrão, nada muda.
- **Mensagens na grade:** sem vínculo, conectando, desativado, offline/fora de alcance, somente depósito, rede vazia e busca sem resultado, centralizadas em uma área rebaixada no lugar dos slots.

## 2. Premissas aplicáveis

[P01](../UPGRADES.md#P01), [P02](../UPGRADES.md#P02), [P03](../UPGRADES.md#P03), [P04](../UPGRADES.md#P04), [P06](../UPGRADES.md#P06) *(exceção S2C aprovada para esta sessão)*, [P07](../UPGRADES.md#P07), [P08](../UPGRADES.md#P08), [P10](../UPGRADES.md#P10), [P11](../UPGRADES.md#P11) e [P12](../UPGRADES.md#P12).

## 3. Terminais nativos auditados

| Backend | Modelo nativo | Leitura usada pelo addon |
| --- | --- | --- |
| AE2 | `MEStorageMenu` + `IncrementalUpdateHelper`: serial por chave, diff por tick contra o `KeyCounter` anterior, `MEInventoryUpdatePacket`; busca e ordenação no cliente. | `IStorageService.getCachedInventory()` (cache que o próprio grid mantém), sem nova varredura. |
| Refined Storage 2 | Listeners do `RootStorage` e lista inicial completa; `getAll()` copia a lista rastreada. | Uma passagem por `getAll()`. |
| Tom's Simple Storage | O block entity do terminal mantém `getStacks()` e só atualiza quando o tracker muda; `TerminalSyncManager` envia IDs inteiros e diffs. | `getStacks()` do terminal sem fio; varredura padrão só se o cache estiver vazio. |
| SCC | `NetworkView.stock(gameTime,false)` varre uma vez por tick e fica em cache por versão. | Listagem padrão do adaptador (`getAvailableItemAmounts`): as chaves de `stock(...)` perdem os componentes do item (verificado em GameTest). |
| Integrated Dynamics | Índice de canal com observadores. | Listagem padrão do adaptador (`getAvailableItemAmounts`); índice próprio fica para depois. |

## 4. Arquitetura implementada

A descrição abaixo usa o NeoForge 1.21.1 como referência; as diferenças dos outros targets estão no fim desta seção ([Diferenças por target](#diferencas-por-target)).

- **`common` (`terminal/`):**
  - `TerminalSyncTracker`: serial estável por identidade dentro da sessão, soma saturada de duplicatas e diff (`full`, `upserts`, `removed`).
  - `TerminalQuery`: busca com `@mod` e `#tag`.
  - `TerminalViewPlanner`: filtro e ordenação determinística (desempate por nome e serial).
  - `TerminalAction`: mapeamento de cliques e quantidade pedida ao cursor.
  - `TerminalLayout`: geometria do painel, deslocamento e rolagem.
  - `CompactAmount`: formatação compacta e exata.
- **Item e receita ([P06](../UPGRADES.md#P06), [P07](../UPGRADES.md#P07)):**
  - `RemoteTerminalUpgradeItem` estende `LinkedStorageUpgradeItem`, limite 1. Como não há upgrade nativo correspondente, não há conflito com upgrade Sophisticated.
  - Receita `minecraft:crafting_shaped`, **exceção deliberada ao padrão P07** (balanceamento de 2026-12-09): olho do ender, bastão do End, lingote de netherite, terminal, comparador de redstone e upgrade base do Sophisticated (`sophisticatedbackpacks:upgrade_base`).
    ```
    Olho do Ender     | Bastão do End | Olho do Ender
    Lingote Netherite | Terminal (tag) | Lingote Netherite
    Comparador        | Upgrade Base   | Comparador
    ```
  - O terminal central é a tag `sophisticated_backpacks_digital_storages_expansion:remote_terminal_sources`, com entradas opcionais (`required: false`) para a receita carregar sem os mods ausentes: AE2 `ae2:wireless_terminal`, Tom's `toms_storage:adv_wireless_terminal` (`ts.adv_wireless_terminal` no 1.20.1, ajustado no `processResources` do Forge), Integrated Terminals `integratedterminals:part_terminal_storage`, SCC `scc:wall_terminal` (Terminal Panel; sem release 1.20.1) e RS `refinedstorage:wireless_grid`. Qualquer um serve, independente do backend vinculado depois.
  - Validação em jogo pendente: receita carregando com subconjuntos de mods e aceitando cada terminal.
  - Ícone original 16×16 em `design/upgrade-refresh/originals/remote_terminal_upgrade.png` (barra de busca sobre grade), exportado pela linha visual; `export_upgrades.py` gera o Terminal para os três targets (1.21.1, 1.20.1 e 26.1.2).
- **Leitura por backend:** `StorageTarget.terminalStocks(ServerPlayer)`, com implementação padrão baseada em `getAvailableItemAmounts` e sobrescritas para AE2, RS e Tom's (seção 3). Cada sobrescrita devolve uma `TerminalKey` com a identidade nativa (`AEItemKey`, `ItemResource`, `StoredItemStack`) e um exemplar de uma unidade; a implementação padrão usa `TerminalKey.of(exemplar)`.
- **Sessão no servidor (`RemoteTerminalUpgradeContainer`):**
  - O cliente abre a sessão com um token ao abrir a aba e a encerra ao fechar. Sem sessão, o custo por tick é uma consulta ao menu aberto, sem acesso à rede ([P11](../UPGRADES.md#P11)). O tick do servidor também encerra a sessão quando a aba deixa de estar aberta, porque a mensagem `close` chega depois da troca de aba e é recusada.
  - Atualização a cada 10 ticks, e no tick seguinte após uma ação. Só envia quando há diff ou mudança de estado/permissões.
  - Conecta com `EXTRACT` e `INSERT` para obter permissões independentes. Sem `EXTRACT` a lista fica vazia: acesso somente de depósito não revela o conteúdo.
  - Falha de listagem registra um aviso uma vez por sessão e aparece como indisponível.
- **Protocolo:**
  - C2S pelo canal nativo do container Sophisticated (`open`, `close`, `click` com serial e ação, configurações).
  - S2C dedicado `RemoteTerminalSyncPayload`: menu, container, token, estado, flags, até 128 entradas e 4.096 remoções por pacote, e páginas fechadas por tamanho (512 KiB de entradas codificadas, para ficar bem abaixo do limite de 1 MiB do payload personalizado). Um stack maior que 900 KiB não cabe em nenhum pacote e simplesmente não aparece na grade. O stack só vai na primeira vez que um serial aparece; depois, somente serial e quantidade.
  - O cliente ignora páginas de outra sessão.
- **Ações (`RemoteTerminalService`, [P08](../UPGRADES.md#P08), [P10](../UPGRADES.md#P10)):**
  - Uma ação por tick. O serial resolve a identidade exata da sessão no servidor; serial desconhecido não faz nada.
  - A quantidade vem do que o adaptador realmente extraiu, nunca da contagem do cliente. O Shift+clique calcula antes o espaço no destino.
  - Extração e inserção rodam sob `StorageTransferGuard`.
  - Sobras voltam à rede e, se ela recusar, ao inventário ou ao chão pela recuperação do jogador.
  - Inserção do cursor remove só o aceito; rede cheia mantém o cursor e mostra mensagem.
- **Cliente:**
  - `RemoteTerminalRepository` guarda as entradas da sessão por serial, com nome, mod e tags em cache. A vista só é recalculada quando muda a revisão, a busca ou as configurações.
  - `RemoteTerminalUpgradeTab` cria o painel a partir do layout e, ao abrir, move-se para o topo da GUI. Oculta para cliques as abas que ficam sob o painel, pede o deslocamento e abre a sessão.
  - `RemoteTerminalPanel` desenha e trata a grade, a busca e os botões (`TerminalDirectionButton`, `TerminalShiftButton`). Redimensiona-se pelo total da lista com `Layout.withEntries` e chama `refreshOpenTabDimension` da aba.
  - **Foco da busca:** o painel fica dentro da aba, então o clique sobe pelo controle de abas e o `ContainerEventHandler` vanilla foca o controle, desfocando a busca no mesmo clique (causa do bug de foco). O painel só pede o foco (`TerminalSearchFocus`) e o mixin cliente aplica `screen.setFocused(search)` no retorno de `StorageScreenBase.mouseClicked`, como o `SearchBox` nativo: teclas vão direto à caixa, a tecla de inventário não fecha a tela e Esc/clique fora tiram o foco.
  - O mixin `StorageScreenTerminalShiftMixin` aplica o deslocamento em `StorageScreenBase.init` depois do `AbstractContainerScreen.init` (NeoForge 1.21.1). No 26.1.2 e no 26.3 o Sophisticated recalcula `leftPos` depois disso, em `updateDimensionsAndSlotPositions`, e o mixin aplica o deslocamento logo após essa atribuição. A troca de deslocamento reconstrói a tela no próximo frame (`RemoteTerminalScreenShift`).
  - **Travamento corrigido (26.1.2 e 26.3):** com o deslocamento sobrescrito, cada reconstrução pedia um maior e o jogo parava de responder em telas estreitas. A posição base agora vem da largura da tela e da GUI, não de `getGuiLeft()`, então um deslocamento não aplicado não acumula.
  - **Fundo acompanha o deslocamento (todos os targets):** o Sophisticated centra o fundo da mochila e o dos slots pela largura da tela, não por `leftPos`, então os dois recebem o mesmo deslocamento por `@ModifyArg`. No 1.21.1 e no Forge 1.20.1 o fundo dos slots tem dois caminhos, ambos cobertos: `renderBg` (mochila sem rolagem) e `drawSlotBg(GuiGraphics, int)` (com rolagem). Conferido em jogo em 2026-12-30 no NeoForge 1.21.1 e no Forge 1.20.1 (cliente de desenvolvimento, área de 480×270 na escala 2; netherite com rolagem e ferro sem rolagem, aba aberta e depois fechada) e, no 26.3, pelo usuário. O 26.1.2 foi apenas compilado; o nome de produção `m_7286_` do 1.20.1 foi conferido no bytecode do Sophisticated Core, não em um cliente de produção.
  - Uma tela nova sempre começa centralizada.
  - **Largura da aba aberta:** o `refreshOpenTabDimension` do Sophisticated conta o título da aba, cuja largura depende da largura da aba. Com o cabeçalho deslocado (`nudgeHeader`), cada recálculo somava o deslocamento e a aba crescia sem parar para a direita. A aba agora recalcula com o cabeçalho na posição nativa, e o painel só redimensiona quando o layout muda de fato (`equals`, não referência). Corrigido nos três targets; validação em jogo pendente.
- **Shift+clique para a rede (servidor):** `StorageContainerQuickMoveMixin` intercepta o método privado `StorageContainerMenuBase.mergeSlotStack` para slots da mochila e do jogador quando a aba aberta é o Terminal. `RemoteTerminalUpgradeContainer.interceptShiftMove` decide: `-1` mantém o nativo; no cliente cancela sem prever; no servidor, com sessão e alvo `INSERT`, insere sob `StorageTransferGuard`, reduz o stack pelo aceito ([P08](../UPGRADES.md#P08), [P10](../UPGRADES.md#P10)) e agenda o diff. A conexão `INSERT` é reutilizada dentro do mesmo tick ([P11](../UPGRADES.md#P11)), então o Shift+duplo-clique conecta uma vez. Rede cheia devolve `false`, encerrando o laço de repetição do vanilla.
- **Estado inicial fechado:** `onInit` remove o `openTabId` do Terminal quando o menu está sendo aberto (não quando os containers são recriados dentro do mesmo menu).

### Diferenças por target

<a id="diferencas-por-target"></a>

- **Forge 1.20.1:** mesmo contrato de `common`, container, serviço, sessão e testes. O S2C usa um `SimpleChannel` (`RemoteTerminalSyncPayload.send`) com a mesma paginação por tamanho. A UI não tem o `StorageScreenBase` do 1.21.1 como ponto de extensão do deslocamento: `AbstractContainerScreenTerminalShiftMixin` (mixin em `AbstractContainerScreen`, fim de `init`) usa `@Accessor("leftPos")` para ler e gravar a posição (um `@Shadow` não entrava no refmap), e o foco da busca é aplicado por `ScreenEvent.MouseButtonPressed.Post`. O fundo é deslocado por um `StorageScreenTerminalShiftMixin` próprio sobre `StorageScreenBase`, com `remap = false` e os dois nomes do método (`renderBg` no desenvolvimento, `m_7286_` em produção). O mixin de Shift+clique usa `remap = false`. Sem SCC.
- **NeoForge 26.1.2:** mesmo contrato e mesma paginação por tamanho. Segue as APIs do 26.1: nomes Mojang sem ofuscação, `Identifier`, `ResourceHandler`/`Transaction` por meio de `LocalItemAccess`, desenho por `GuiGraphicsExtractor` (`extract*`), eventos de entrada `MouseButtonEvent`/`KeyEvent`/`CharacterEvent`, definição de item em `items/remote_terminal_upgrade.json` com o `linked_state`, e payload registrado por `event.registrar("1").playToClient`. Todos os cinco backends.
- **1.21.1:** a paginação por tamanho foi acrescentada nesta etapa (antes só havia o limite de 128 entradas).

### Exceção de rede ([P06](../UPGRADES.md#P06))

O canal nativo do container só leva C2S. A lista da rede precisa de S2C, então o Terminal usa um único payload S2C dedicado, no mesmo modelo da exceção do catálogo de Crafting no 26.1.2. Esse payload é efêmero, ligado à sessão do menu aberto e enviado só com a aba aberta. Consulta, ações e validação continuam no container nativo.

## 5. Matriz de compatibilidade por backend

| Backend | Suporte | Observações |
| --- | --- | --- |
| AE2 | Sim | Cache do grid; exige ponto de acesso ativo e energia. Permissões `INSERT`/`EXTRACT` independentes. |
| Refined Storage | Sim | `getAll()` do `RootStorage`; permissões independentes. |
| Tom's Simple Storage | Sim | Cache `getStacks()` do terminal; sem simulação pública de inserção, sobra volta ao cursor ou à recuperação. |
| Integrated Dynamics + Tunnels | Sim | Listagem padrão do adaptador; índice nativo ainda não usado. |
| SCC (NeoForge 1.21.1 e 26.1.2) | Sim | Listagem padrão do adaptador, com componentes preservados; somente itens. Não existe no Forge 1.20.1. |

Alcance, energia e permissões seguem [P03](../UPGRADES.md#P03): o terminal não amplia o alcance nativo.

**Limitação observada no adaptador do Tom's do NeoForge 1.21.1 (compartilhado, não corrigida):** a inserção só encontra slots depois que o estoque do terminal Tom's foi lido ao menos uma vez. A aba do Terminal faz essa leitura ao abrir; o efeito nos demais upgrades antes de qualquer leitura não foi testado. O adaptador do 26.1.2 inicializa o tracker antes da primeira operação e não tem essa limitação; no Forge 1.20.1 o Tom's não é suportado.

## 6. Fluxo operacional, falhas e ciclo de vida

1. O jogador abre a mochila: o terminal está fechado e a mochila centralizada.
2. Ao clicar na aba, o painel abre, a mochila é deslocada se preciso e o cliente envia `open` com um token novo.
3. O servidor valida o menu, a aba aberta e o contexto ([P04](../UPGRADES.md#P04)), conecta e envia a lista completa paginada.
4. Enquanto aberta, a cada 10 ticks o servidor envia somente o diff, quando houver.
5. Um clique leva serial e ação; o servidor executa com as quantidades reais e atualiza no tick seguinte.
6. Ao fechar a aba ou a mochila, a sessão termina e o estado transitório é descartado; nada da lista é persistido no item.

## 7. Etapas de entrega e gates de validação

- [x] Exceção S2C do Terminal registrada em [UPGRADES.md](../UPGRADES.md#P06).
- [x] `common`: tracker, busca, ordenação, ações, layout e formatação, com testes unitários em `TerminalCommonTest`.
- [x] NeoForge 1.21.1: item, receita, tag, traduções EN/PT-BR, adaptadores, container, payload, aba, painel e deslocamento da GUI.
- [x] Ícone original 16×16 e variantes/animações geradas para o 1.21.1.
- [x] Regressões automatizadas no NeoForge 1.21.1: cliques e meia stack, Shift+clique por destino, somente inserção/extração, rede cheia, proteção contra ciclo, pacote de sessão encerrada ou forjado, recuperação, configurações e paginação/codec (GameTests com rede em memória), mais um fluxo com blocos nativos de AE2, RS, Tom's, SCC e Integrated Dynamics. `runGameTestServer -PbackendProfile=all`: 31/31 em 2026-12-09. Não cobre a GUI.
- [x] Porte para Forge 1.20.1 e NeoForge 26.1.2 (2026-12-09): item, receita, tag, traduções, ícone/animações, adaptadores, container, serviço, payload, aba, painel, mixins e os mesmos GameTests. `runGameTestServer -PbackendProfile=all`: Forge 1.20.1 47/47 (15 do Terminal, sem SCC), NeoForge 1.21.1 32/32 (16 do Terminal) e NeoForge 26.1.2 com 151 cenários exigidos pelo gate (16 do Terminal). O gate de cada target exige os nomes dos cenários do Terminal; `tools/verify-jar.mjs` confere item, receita, tag, traduções, mixins e o container no JAR dos três targets. `build` (JUnit, `verifyIntegratedResources`/verificação do JAR de produção) aprovado nos três targets em 2026-12-09, e `:common:test` aprovado.
- [x] Polimento de UI (2026-12-08): busca em linha própria com dica, barra de ferramentas, rodapé com status, altura conforme o conteúdo, correção do foco da busca e Shift+clique configurável para mochila e inventário. `:common:test` e compilação do 1.21.1 aprovados; sem validação em jogo.
- [ ] **Validação manual em jogo ([P12](../UPGRADES.md#P12)):** aparência e alinhamento do painel em várias escalas de GUI e tamanhos de mochila, deslocamento e redução de colunas, altura com rede vazia/pequena/grande, foco e digitação na busca (inclusive a tecla de inventário e JEI), os três destinos de Shift+clique (incluindo rede cheia, sem `INSERT` e Shift+duplo-clique), estado fechado ao reabrir, redes grandes (centenas de tipos), servidor dedicado e os cinco backends — em cada um dos três targets (Forge 1.20.1 e NeoForge 26.1.2 ainda não foram abertos em jogo; os mixins de cliente e o desenho da GUI não têm cobertura automatizada).

## 8. Decisões tomadas sobre as questões em aberto

1. **Acesso sem fio:** [P03](../UPGRADES.md#P03) estrita; apenas o alcance nativo.
2. **Tamanho:** painel expandido com a altura da GUI, conforme pedido do usuário.
3. **Shift+clique no inventário e na mochila:** ~~mantém o comportamento nativo~~ — revisto pelo usuário em 2026-12-08: configurável por dois botões persistidos (mochila → inventário/rede; inventário → mochila/rede), padrão nativo. Implementado com Mixin em `mergeSlotStack` (seção 4). Sem `INSERT`, vale o caminho nativo inteiro; rede cheia deixa a sobra no slot.
4. **Busca sincronizada com JEI/EMI:** fora desta entrega.

[Critérios comuns](../UPGRADES.md#P12) · [Voltar ao catálogo](../UPGRADES.md)

## Target NeoForge 26.3

P01–P12: o [porte 26.3](../PORT_26_3.md) preserva o comportamento desta função com AE2, Tom's e Integrated Dynamics; Refined Storage e SCC não têm versão 26.3. Os cliques passam por `client/MouseButtons`, porque o SDL numera os botões de outra forma. O smoke de cliente confere, nas três redes, busca digitada, pilha, metade, devolução de um item, Shift + clique e rolagem. Evidências e limites no registro do porte.
