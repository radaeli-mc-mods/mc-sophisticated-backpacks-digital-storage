# Remote Terminal — plano de implementação

> **Plano oficial** · Promovido de [docs/roadmap/novos/TERMINAL.md](../roadmap/novos/TERMINAL.md) em 2026-12-07 com as decisões do usuário sobre interface, estado inicial e custo de leitura. **Estado:** implementado somente no NeoForge 1.21.1; Forge 1.20.1 e NeoForge 26.1.2 pendentes.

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
| SCC | `NetworkView.stock(gameTime,false)` varre uma vez por tick e fica em cache por versão. | `withoutGhosts(stock(...).sorted())`, ignorando fluidos, químicos, almas e source. |
| Integrated Dynamics | Índice de canal com observadores. | Listagem padrão do adaptador (`getAvailableItemAmounts`); índice próprio fica para depois. |

## 4. Arquitetura implementada (NeoForge 1.21.1)

- **`common` (`terminal/`):**
  - `TerminalSyncTracker`: serial estável por identidade dentro da sessão, soma saturada de duplicatas e diff (`full`, `upserts`, `removed`).
  - `TerminalQuery`: busca com `@mod` e `#tag`.
  - `TerminalViewPlanner`: filtro e ordenação determinística (desempate por nome e serial).
  - `TerminalAction`: mapeamento de cliques e quantidade pedida ao cursor.
  - `TerminalLayout`: geometria do painel, deslocamento e rolagem.
  - `CompactAmount`: formatação compacta e exata.
- **Item e receita ([P06](../UPGRADES.md#P06), [P07](../UPGRADES.md#P07)):**
  - `RemoteTerminalUpgradeItem` estende `LinkedStorageUpgradeItem`, limite 1. Como não há upgrade nativo correspondente, não há conflito com upgrade Sophisticated.
  - Receita `minecraft:crafting_shaped` no padrão P07 com `sophisticatedbackpacks:upgrade_base` no centro.
  - Ícone original 16×16 em `design/upgrade-refresh/originals/remote_terminal_upgrade.png` (barra de busca sobre grade), exportado pela linha visual; `export_upgrades.py` restringe o Terminal ao target 1.21.1.
- **Leitura por backend:** `StorageTarget.terminalStocks(ServerPlayer)`, com implementação padrão baseada em `getAvailableItemAmounts` e sobrescritas para AE2, RS, Tom's e SCC (seção 3). Cada adaptador devolve uma `TerminalKey` com a identidade nativa (`AEItemKey`, `ItemResource`, `StoredItemStack`, `StackKey` do SCC) e um exemplar de uma unidade.
- **Sessão no servidor (`RemoteTerminalUpgradeContainer`):**
  - O cliente abre a sessão com um token ao abrir a aba e a encerra ao fechar. Sem sessão, o custo por tick é uma consulta ao menu aberto, sem acesso à rede ([P11](../UPGRADES.md#P11)).
  - Atualização a cada 10 ticks, e no tick seguinte após uma ação. Só envia quando há diff ou mudança de estado/permissões.
  - Conecta com `EXTRACT` e `INSERT` para obter permissões independentes. Sem `EXTRACT` a lista fica vazia: acesso somente de depósito não revela o conteúdo.
  - Falha de listagem registra um aviso uma vez por sessão e aparece como indisponível.
- **Protocolo:**
  - C2S pelo canal nativo do container Sophisticated (`open`, `close`, `click` com serial e ação, configurações).
  - S2C dedicado `RemoteTerminalSyncPayload`: menu, container, token, estado, flags, até 128 entradas e 4.096 remoções por pacote. O stack só vai na primeira vez que um serial aparece; depois, somente serial e quantidade.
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
  - O mixin `StorageScreenTerminalShiftMixin` aplica o deslocamento em `StorageScreenBase.init` depois do `AbstractContainerScreen.init`. A troca de deslocamento reconstrói a tela no próximo frame (`RemoteTerminalScreenShift`).
  - Uma tela nova sempre começa centralizada.
- **Shift+clique para a rede (servidor):** `StorageContainerQuickMoveMixin` intercepta o método privado `StorageContainerMenuBase.mergeSlotStack` para slots da mochila e do jogador quando a aba aberta é o Terminal. `RemoteTerminalUpgradeContainer.interceptShiftMove` decide: `-1` mantém o nativo; no cliente cancela sem prever; no servidor, com sessão e alvo `INSERT`, insere sob `StorageTransferGuard`, reduz o stack pelo aceito ([P08](../UPGRADES.md#P08), [P10](../UPGRADES.md#P10)) e agenda o diff. A conexão `INSERT` é reutilizada dentro do mesmo tick ([P11](../UPGRADES.md#P11)), então o Shift+duplo-clique conecta uma vez. Rede cheia devolve `false`, encerrando o laço de repetição do vanilla.
- **Estado inicial fechado:** `onInit` remove o `openTabId` do Terminal quando o menu está sendo aberto (não quando os containers são recriados dentro do mesmo menu).

### Exceção de rede ([P06](../UPGRADES.md#P06))

O canal nativo do container só leva C2S. A lista da rede precisa de S2C, então o Terminal usa um único payload S2C dedicado, no mesmo modelo da exceção do catálogo de Crafting no 26.1.2. Esse payload é efêmero, ligado à sessão do menu aberto e enviado só com a aba aberta. Consulta, ações e validação continuam no container nativo.

## 5. Matriz de compatibilidade por backend

| Backend | Suporte | Observações |
| --- | --- | --- |
| AE2 | Sim | Cache do grid; exige ponto de acesso ativo e energia. Permissões `INSERT`/`EXTRACT` independentes. |
| Refined Storage | Sim | `getAll()` do `RootStorage`; permissões independentes. |
| Tom's Simple Storage | Sim | Cache `getStacks()` do terminal; sem simulação pública de inserção, sobra volta ao cursor ou à recuperação. |
| Integrated Dynamics + Tunnels | Sim | Listagem padrão do adaptador; índice nativo ainda não usado. |
| SCC (NeoForge) | Sim | Estoque do `NetworkView` sem fantasmas; somente itens. |

Alcance, energia e permissões seguem [P03](../UPGRADES.md#P03): o terminal não amplia o alcance nativo.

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
- [ ] Regressões automatizadas no target: cliques e meia stack, Shift+clique por destino, somente inserção/extração, rede cheia, proteção contra ciclo, pacote de sessão encerrada ou forjado.
- [ ] Porte para Forge 1.20.1 e NeoForge 26.1.2.
- [x] Polimento de UI (2026-12-08): busca em linha própria com dica, barra de ferramentas, rodapé com status, altura conforme o conteúdo, correção do foco da busca e Shift+clique configurável para mochila e inventário. `:common:test` e compilação do 1.21.1 aprovados; sem validação em jogo.
- [ ] **Validação manual em jogo ([P12](../UPGRADES.md#P12)):** aparência e alinhamento do painel em várias escalas de GUI e tamanhos de mochila, deslocamento e redução de colunas, altura com rede vazia/pequena/grande, foco e digitação na busca (inclusive a tecla de inventário e JEI), os três destinos de Shift+clique (incluindo rede cheia, sem `INSERT` e Shift+duplo-clique), estado fechado ao reabrir, redes grandes (centenas de tipos), servidor dedicado e os cinco backends.

## 8. Decisões tomadas sobre as questões em aberto

1. **Acesso sem fio:** [P03](../UPGRADES.md#P03) estrita; apenas o alcance nativo.
2. **Tamanho:** painel expandido com a altura da GUI, conforme pedido do usuário.
3. **Shift+clique no inventário e na mochila:** ~~mantém o comportamento nativo~~ — revisto pelo usuário em 2026-12-08: configurável por dois botões persistidos (mochila → inventário/rede; inventário → mochila/rede), padrão nativo. Implementado com Mixin em `mergeSlotStack` (seção 4). Sem `INSERT`, vale o caminho nativo inteiro; rede cheia deixa a sobra no slot.
4. **Busca sincronizada com JEI/EMI:** fora desta entrega.

[Critérios comuns](../UPGRADES.md#P12) · [Voltar ao catálogo](../UPGRADES.md)
