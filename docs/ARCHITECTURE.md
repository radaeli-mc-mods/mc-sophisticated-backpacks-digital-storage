# Base de desenvolvimento dos upgrades

**Baseline de aceite — 2026-11-25 (P12):** o usuário informou validação em jogo nos três loaders e betas sem feedback negativo. Esse aceite substitui as anotações antigas de pendência geral de Integrated Dynamics, sem comprovar individualmente cada cenário das listas históricas. As correções desta auditoria têm evidência automatizada própria; não houve nova sessão manual de jogo nesta rodada. Veja o [relatório e a matriz de correções](relatorio-integrated-dynamics.md).

## Escopo

O projeto contém também o target Minecraft 26.1.2/NeoForge 26.1.2.124/Java 25, descrito no [porte](PORT_26_1_2.md). As evidências de teste e a aceitação manual são separadas (P12). As plataformas preservadas são Minecraft 1.21.1/NeoForge 21.1.238/Java 21 e Minecraft 1.20.1/Forge 47.4.10/Java 17. O mod se chama **Sophisticated Backpacks - Digital Storages Expansion**, com ID `sophisticated_backpacks_digital_storages_expansion` e pacote Java `com.radaeli.sophisticatedbackpacksdigitalstoragesexpansion`. Itens e receitas usam esse mesmo namespace. Os nove upgrades têm implementações específicas para os três targets. Forge compila e produz um JAR reobfuscado. A validação operacional em jogo é registrada por upgrade.

Os nove upgrades aparecem em uma aba criativa própria. A tooltip base do Sophisticated usa `item.<namespace>.<item>.tooltip`, com textos em inglês e português.

A hierarquia compartilhada das tooltips segue [P02](UPGRADES.md#P02): nome nativo → descrição em `GRAY` → status em `DARK_GRAY`, destacando somente o backend vinculado em `GREEN` → instrução de desvínculo em `DARK_GRAY`, somente se houver vínculo. `LinkedStorageUpgradeItem` preserva as linhas traduzidas pelo Sophisticated e aplica essa apresentação aos oito itens em EN-US/PT-BR. `StorageText.tooltipSummary` estiliza o resumo do item; o resumo das abas permanece independente. Pump acrescenta seu aviso de fluido pendente ao status por `getLinkStatus`, antes da instrução. Endereço avançado usa `DARK_GRAY`; nenhuma rede é resolvida para montar a tooltip.

Cada função tem seu próprio item universal, configurado manualmente para um endpoint de AE2, Refined Storage ou Tom’s, e também SCC nos targets NeoForge. Os serviços cobrem inserção, extração, pickup, magnetismo, reposição, alimentação, alquimia, crafting e bombeamento de fluidos AE2/RS/SCC; SCC limita as identidades de fluidos conforme sua API. Tom’s continua sem capacidade de fluidos. Integrated Dynamics + Integrated Tunnels atende os nove upgrades nos três targets, com vínculo Omni e quinto estado visual. As diferenças nativas e os testes do port estão no [registro](integrations/INTEGRATED_DYNAMICS_26_1_2.md) e no [relatório consolidado](relatorio-integrated-dynamics.md).

## Estrutura multiloader

No Forge, a configuração Mixin declara explicitamente o refmap gerado para resolver o accessor de `ItemEntity.pickupDelay` em produção (`f_31986_:I`). MixinExtras Forge 0.4.1 acompanha o JAR por Jar-in-Jar para o `PickupContextMixin`, sem depender de outro mod que forneça a biblioteca. O gate `verifyForgeProductionJar` inspeciona o artefato de `reobfJar`; `testForgeProductionJarVerification` exercita arquivos danificados com o mesmo verificador. Esses gates pertencem a `check` e não substituem gameplay, conforme P01/P12 e [MULTILOADER.md](MULTILOADER.md).

A raiz coordena `common` e builds independentes em `targets/1.20.1/forge`, `targets/1.21.1/neoforge`, `targets/26.1.2/neoforge` e `targets/26.3/neoforge`. `common` tem Java 17 sem dependências de Minecraft e suas fontes são incorporadas nos quatro artefatos. O código com tipos Minecraft é compilado separadamente no loader correspondente; não existe binário de Minecraft compartilhado entre versões. O estado e os limites de validação do Forge estão em [MULTILOADER.md](MULTILOADER.md).

## Responsabilidades

| Parte | Responsabilidade |
| --- | --- |
| `LinkedStorageUpgradeItem` | Item Sophisticated, limite por storage, dica de vínculo e tooltip. |
| `EndpointLinkHandler` | Interação de vínculo para itens que implementam `ManuallyLinkedUpgrade`. Mantém o vínculo anterior quando o novo destino falha. |
| `LinkedStorageUpgradeWrapper` | Leitura, escrita, remoção e salvamento do vínculo pelo ciclo de vida nativo do Sophisticated. Expõe o filtro transitório de proteção de IO. |
| `LinkedStorageUpgradeContainer` | Validação dos pedidos no servidor, verificação de habilitação e limite de uma operação por tick do container; o desvínculo usa receita compartilhada. |
| `UpgradeOperationContext` | Origem e inventário obtidos do menu atual, após validar container, aba, validade do menu e wrapper instalado. |
| `LinkedStorageUpgradeTab` | Controles de vínculo e descrição da rede, atualizada quando o wrapper sincroniza. |
| `StorageAdapter` | Identificação e resolução de um backend opcional. |
| `StorageAdapterRegistry` | Registro dos adaptadores instalados e checagens comuns de dimensão, chunk e proteção. |
| `StorageConnection` | Resultado explícito da tentativa de acesso; diferencia vínculo ausente, mod ausente, dimensão indisponível, chunk descarregado, endpoint removido e acesso recusado. |
| `StorageTarget` | Endpoint resolvido para uma operação, com conectividade nativa, consulta, presença, inserção e extração de itens. |
| `StorageOperation` / `StoredItemAmount` | Autorização independente de inserção/extração e identidades com contagens `long`. |
| `FluidStorageTarget` / adaptadores | Contrato opcional de fluidos, consulta/simulação/extração/inserção em mB para AE2 e RS. |
| `ItemInsertion` | Destino de inserção associado ao jogador da operação, independente de menus e de classes dos backends. |
| `ItemTransferService` | Transferência com filtro, simulação limitada à origem, inserção real, recuperação de sobra e contagem do resultado. |
| `StorageTransferGuard` / `TransferInputFilter` | Bloqueio temporário de entrada externa na origem através de `IIOFilterUpgrade`, evitando que a rede deposite de volta na mesma mochila. |
| `DepositService` | Orquestração específica do depósito, reutilizando `DepositFilterLogic` e os serviços comuns. |
| `RestockService` / `UpgradeItemSources` | Extração de rede e mochila, com retorno de sobras; a segunda baseia-se em identidades e quantidades consultadas a cada operação. |
| Serviços Pickup/Magnet/Refill/Feeding/Alchemy | Roteamento por prioridade; automações de portador revalidam wrapper instalado/habilitado. Magnet também aceita o tick colocado com jogador elegível próximo e aplica a exceção nativa `AllowMachineRemoteMovement`; Refill `ANY` completa pilhas compatíveis antes de ocupar slots vazios. Feeding e Alchemy guardam consumíveis em reservas do item. |
| `PumpService` / `PumpReservation` | Contexto do portador ou jogador próximo à mochila colocada, alvos nativos e reserva persistida de até 1.000 mB; recupera reservas pendentes mesmo com Pump desativado e não inicia novas transferências nesse estado; Tom’s pausa a função. |
| `PumpStorageRouter` / `PumpTransferService` | Prioridade por operação, complemento parcial entre rede/tanque, seleção por fluido/componentes, simulação e recuperação. |
| `StorageTransferGuard` / `FluidTransferGuard` / `GuardedFluidHandler` | Escopos aninháveis de proteção de entrada/saída; o Mixin envolve a capability externa e verifica o bloqueio em cada chamada, inclusive em referências já em cache. |

```mermaid
flowchart TD
    Tab[Aba Sophisticated] --> Container[Container compartilhado]
    Container --> Context[Contexto validado no servidor]
    Context --> Deposit[Serviço de depósito]
    Deposit --> Registry[Registro de adaptadores]
    Registry --> AE2[AE2]
    Registry --> RS[Refined Storage]
    Registry --> Toms[Tom's]
    Deposit --> Transfer[Transferência compartilhada]
    Transfer --> Input[ItemInsertion]
    Deposit --> Guard[Proteção de IO Sophisticated]
```

## Ciclo de vida e segurança da operação

O wrapper persiste apenas backend, dimensão e posição. A aba e o item podem ler esses dados sem resolver uma rede ou carregar classes de um backend opcional. Objetos de jogador, bloco, rede e inventário não são salvos no item.

Cada pedido usa o container efetivamente aberto em `player.containerMenu`. A validação compara a identidade do container e do wrapper instalado, e consulta `getOpenContainer()`. O campo `UpgradeContainerBase.isOpen()` não é a autoridade: ele pode estar desatualizado imediatamente após instalar um upgrade. O mesmo guard protege alterações de filtro e ações.

O cliente envia somente o nome da ação pelo protocolo do Sophisticated. Origem, jogador, endpoint persistido e inventário são obtidos no servidor. Pedidos de um container removido, de uma aba fechada ou de um menu inválido são ignorados. As operações de transferência respeitam o estado habilitado do upgrade.

`StorageTarget` é transitório. Não armazená-lo em campos de wrappers ou containers: uma rede pode perder energia, mudar de topologia ou desaparecer. Cada operação passa novamente por `StorageAdapterRegistry.connect`. As verificações comuns consultam o mundo do endpoint e não carregam chunks.

## Transferência e proteção da origem

O motor captura os itens e quantidades presentes no começo da operação. Em cada slot, trabalha com cópias e limita a oferta à quantidade inicial ainda disponível. Itens repostos ou devolvidos a slots que estavam vazios não entram em uma segunda transferência no mesmo pedido.

A simulação informa uma estimativa. A contagem transferida vem da sobra devolvida pela inserção real, não da simulação. A recuperação tenta o slot original, os outros slots da origem e, por último, o callback de recuperação. No depósito manual, esse callback usa o inventário do jogador e a recuperação nativa de itens que não cabem.

A versão auditada de `InventoryHelper.transfer` do Sophisticated Core descarta a sobra da inserção real. Por isso o motor compartilhado mantém explicitamente a recuperação, usando os inventários e filtros nativos. O comportamento pode ser conferido no JAR fixado em [libs/README.md](../libs/README.md) com `javap -c -p net.p3pp3rf1y.sophisticatedcore.util.InventoryHelper`.

Durante a transferência, abrir `StorageTransferGuard.blockExternalInsertion(storage)` em um `try` com recursos. O filtro de IO compartilhado recusa inserções pela interface pública da própria origem, inclusive na simulação. A recuperação interna continua usando `getInventoryForUpgradeProcessing()`. O guard usa o UUID de conteúdo do Sophisticated para reconhecer wrappers que representam o mesmo inventário, suporta escopos aninhados e é removido ao fechar o escopo, inclusive após exceções.

Fora da operação, o filtro transitório mantém a combinação nativa dos filtros de IO: listas de permissão continuam se combinando por OR; a presença de listas de bloqueio mantém a combinação por AND. Ele não grava atributos nem acrescenta slots de filtro. Testes exercitam essas combinações através de `FilteredItemHandler` do Sophisticated.

Adaptadores devem devolver sobras válidas do mesmo item e componentes e não alterar os argumentos recebidos. AE2 e RS normalizam contagens nativas `long` antes de convertê-las para `int`. Uma exceção de um backend após uma inserção parcial não oferece informação suficiente para rollback; não reinserir cegamente toda a oferta nesse caso.

## Integrações

## Estado implementado

| Upgrade | Implementação presente | Cenários da lista histórica (sem aceite individual registrado) |
| --- | --- | --- |
| Deposit | Ação pela GUI, filtros nativos, recuperação e conflito com Deposit Sophisticated. | Regressão após refatoração em AE2, RS e Tom’s. |
| Restock | Extração por identidade, filtros, capacidade e recuperação. Reutiliza `DepositFilterLogic` com modo de inventário, não o `ContentsFilterLogic` descrito inicialmente no plano. | Conteúdo filtrado, quantidades parciais e filtros GUI. |
| Pickup | Contexto de coleta original delimitado por MixinExtras e serviço de roteamento com retorno de sobra. | Coleta real, prioridades, mochilas múltiplas e conexão. |
| Magnet | Raio do Magnet avançado Sophisticated, bloqueadores nativos via accessor, delay infinito nativo, contextos carregado/colocado e atualização parcial de entidades. | Elegibilidade, coexistência com Pickup e alcance em mundo. |
| Refill | Regras por filtro/slot-alvo e seleção de bloco com extração e tentativa de recuperação; `ANY` preenche pilhas parciais compatíveis antes de usar slots vazios. | Mãos, toolbar, seleção, slot modificado e limites de inventário. |
| Feeding | Condições nativas, uma unidade por operação e reserva persistida; retorno de recipiente. | Tipos de comida, limiares, efeitos de uso e interrupções. |
| Alchemy | Definições nativas, condições, duração escalada por ticks e reserva persistida. | Lista extensível, aplicações reais, efeitos e interrupções/reinício. |
| Pump | Mãos, seis handlers adjacentes e mundo; mochila equipada/na mão/colocada; roteamento parcial, mínimo de um balde, guard de capability em cache e recuperação de reserva mesmo desativado. | Regressão em jogo com AE2/RS, proteção/vaporização e interrupções. |
| Crafting | Bancada nativa 3×3 com seletor de receitas, busca na mochila e na rede, preenchimento parcial e seleção do resultado nativo. | GUI, recipientes, persistência, multiplayer e redes reais. |
| Remote Terminal | Painel expandido com busca, ordenação, grade rolável com altura conforme o conteúdo e ações de cursor/Shift+clique, incluindo Shift+clique configurável da mochila e do inventário para a rede; lista completa e diffs por sessão. | Aparência em escalas de GUI, deslocamento, foco da busca, Shift+clique para a rede, redes grandes, servidor dedicado e os cinco backends. |

Os controles de prioridade Rede primeiro / Mochila primeiro usam o mesmo botão 16×16 da aba Magnet em Pickup, Magnet, Refill, Feeding, Alchemy, Pump e Crafting. Os toggles de interação do Pump usam os sprites 16×16 e os tooltips da aba Pump avançada do Sophisticated Core. Na aba Pump, a posição dos controles acompanha a altura do filtro nativo; o vínculo ocupa uma linha separada com 8 px de distância do botão de prioridade, e a aba usa o dimensionamento automático nativo (P02/P06). Seletores por slot ou condição continuam com o controle compacto próprio.

### Crafting remoto

[Plano individual](upgrades/CRAFTING.md) · P01–P08, P10–P12

`RemoteCraftingUpgradeItem`, seu wrapper, container e aba estendem as classes nativas da bancada. O vínculo e o desvínculo usam `ManuallyLinkedUpgrade`, também implementado pela base dos outros itens. A receita `sophisticatedcore:upgrade_next_tier` usa o padrão P07 e copia os dados da bancada original via componentes no NeoForge e NBT no Forge.

O seletor consulta as receitas sincronizadas de formato fixo e sem formato. O servidor recebe o ID da receita e a identidade do menu pelo canal nativo, valida a sessão e resolve a receita no gerenciador atual. A origem vem de `UpgradeOperationContext`, incluindo a posição da mochila colocada. A prioridade usa o mesmo valor persistido dos demais upgrades.

`CraftingFillEngine` em `common` concentra geometria shaped/shapeless, espelhamento e offsets, atribuição capacitada de ingredientes, prioridade, cálculo de déficits, preenchimento simples/lote, extração, replanejamento e recuperação. Não depende de Minecraft nem de APIs de loader, Sophisticated ou JEI. Cada target adapta suas receitas, stacks, matriz e fontes via `UpgradeItemSources`; o servidor continua validando o menu e o contexto nativo. `IngredientAssignment` permanece compartilhado e determinístico. Uma grade completa seleciona o resultado pelo container nativo; grades parciais mantêm resultados nativos concorrentes.

P04/P06/P08: nos três targets, a ponte `RemoteCraftingFill` invalida a matriz com `setChanged()` antes de cada `setItem()`. Nos JARs fixados, `CraftingItemHandler.setItem()` chama o recálculo nativo antes de limpar seu cache de ingredientes; sem essa invalidação antecipada, completar uma grade parcial pode recalcular sobre o conteúdo anterior e deixar o resultado vazio. O resultado, consumo e recipientes continuam sob responsabilidade do container nativo; a correção atende tanto à busca manual quanto aos pedidos SINGLE/MAX do visualizador, sem depender do backend.

O contrato interno `RecipeTransferRequest` contém ID de receita e modo `SINGLE`/`MAX`; `RecipeViewerAdapter` e `RecipeViewerIntegrationRegistry` não importam JEI. Nos três targets, `RemoteCraftingJeiPlugin` registra um handler para `BackpackContainer` e crafting usando JEI 15.56.0.205, 19.64.0.455 e 29.47.0.110. Sem Shift, chama o handler nativo do Sophisticated e delega ao servidor apenas quando ele retorna erro apresentado ao jogador e existe endpoint salvo. Com Shift e endpoint, valida sem mutar a grade e solicita o lote. Só esse pedido inclui o inventário do jogador como fonte. A prontidão exige runtime ativo e o handler do addon selecionado para o menu e categoria atuais; o callback de encerramento limpa o runtime. Sem endpoint, o fluxo nativo continua; JEI é opcional e não é empacotado.

A configuração client-side `[crafting] manualControls` usa `AUTO`, `SHOW` e `HIDE` nos três targets. `AUTO` oculta seletor e Buscar ingredientes somente quando o handler JEI está pronto para o menu atual. O botão da aba persiste `SHOW` ou `HIDE`; a seleção, a grade e a prioridade não são alteradas pela visibilidade. A aba ajusta sua altura e reavalia o runtime enquanto está aberta. O callback nativo de reabastecimento continua tentando mochila/inventário antes da rede, sem depender da prioridade de busca.

Nos três targets, o wrapper da bancada remota estende o callback nativo de `Refill crafting grid`: tenta primeiro as fontes locais do Sophisticated, incluindo armazenamento da mochila e inventário do jogador. Se faltar a unidade exata, resolve o contexto da aba aberta e extrai uma unidade compatível da rede vinculada. Nesse callback as fontes locais sempre têm prioridade, independentemente da prioridade configurada para buscar uma receita. A extração usa `UpgradeItemSources` e os guards/autorização dos adaptadores existentes; esse caminho só é executado no servidor com a bancada remota aberta e instalada no menu atual.

Os handlers de transferência dos JARs AE2 JEI Integration 1.2.1 e Refined Storage JEI Integration 1.0.0 serviram de referência. O AE2 trata a disponibilidade remota e os slots faltantes no handler de crafting; o RS cria handlers próprios por menu de crafting grid e transfere a partir do repositório. O POC deste addon conecta a checagem do handler Sophisticated ao preenchimento remoto já existente. A ordem dos plugins JEI/Sophisticated interfere na substituição do handler; em 2026-11-12, o usuário confirmou em jogo o funcionamento das integrações implementadas. A validação multiplayer permanece aberta.

### Remote Terminal (Forge 1.20.1, NeoForge 1.21.1, 26.1.2 e 26.3)

[Plano individual](upgrades/TERMINAL.md) · P01–P04, P06–P08, P10–P12

A sincronização segue os terminais nativos auditados (AE2 `IncrementalUpdateHelper`, cache do terminal Tom's, listeners do RS2). Com a aba aberta, o servidor envia a lista completa e depois apenas diffs a cada 10 ticks; busca e ordenação ficam no cliente. `TerminalSyncTracker` (em `common`) atribui seriais estáveis por identidade dentro da sessão; o stack só é enviado na primeira aparição do serial. Cada adaptador implementa `StorageTarget.terminalStocks`, lendo a estrutura que o backend já mantém: `getCachedInventory()` no AE2, `getAll()` no RS, e `getStacks()` do terminal Tom's. SCC e Integrated Dynamics usam a listagem padrão (no SCC, as chaves de `stock(...)` perdem os componentes do item).

C2S usa o canal nativo do container (`LinkedStorageUpgradeContainer.handleSessionPacket`); o único S2C é `RemoteTerminalSyncPayload`, a exceção P06 registrada em [UPGRADES.md](UPGRADES.md#P06). Com a aba fechada, o custo por tick do jogador é uma consulta ao menu, sem acesso à rede (P11). Ações aceitam um clique por tick, resolvem a identidade pelo serial no servidor, usam as quantidades reais do adaptador sob `StorageTransferGuard` e devolvem sobras à rede ou à recuperação do jogador (P08/P10).

No cliente, `RemoteTerminalUpgradeTab` substitui a aba pequena por um painel preso à borda direita e alinhado ao topo, com altura limitada à da GUI e ajustada ao total da lista (mínimo de 3 linhas). Busca, barra de ferramentas (ordenação à esquerda, destinos de Shift+clique à direita), grade e rodapé com status seguem `TerminalLayout`. O foco da busca é aplicado pelo mixin cliente no retorno de `StorageScreenBase.mouseClicked` (`TerminalSearchFocus`), porque o vanilla foca o controle de abas durante o próprio clique. O Shift+clique de slots da mochila e do jogador pode ir à rede: `StorageContainerQuickMoveMixin` intercepta `mergeSlotStack` com a aba aberta e delega a `RemoteTerminalUpgradeContainer.interceptShiftMove`, que usa `INSERT`, `StorageTransferGuard` e quantidades aceitas (P08/P10), ou devolve o roteamento nativo. `TerminalLayout` calcula colunas (9 a 5), linhas, espaçamentos e o deslocamento mínimo da GUI para a esquerda. O mixin `StorageScreenTerminalShiftMixin` aplica esse deslocamento em `StorageScreenBase.init` (no 26.1.2 e no 26.3, em `updateDimensionsAndSlotPositions`, logo após o Sophisticated recalcular `leftPos`), e `RemoteTerminalScreenShift` reconstrói a tela no frame seguinte quando ele muda. No Forge 1.20.1 o `leftPos` é deslocado por `AbstractContainerScreenTerminalShiftMixin`. Como o Sophisticated centra o fundo da mochila e o dos slots pela largura da tela, `StorageScreenTerminalShiftMixin` aplica o mesmo deslocamento a esses dois desenhos por `@ModifyArg`, nos quatro targets. Abas cobertas pelo painel ficam invisíveis para cliques enquanto ele está aberto. `RemoteTerminalUpgradeContainer.onInit` remove o `openTabId` do Terminal ao abrir o menu, então a mochila sempre abre centralizada com o terminal fechado.

Verificação em 2026-12-07: `:common:test` (11 testes do Terminal) e `build` do target 1.21.1 (102 testes JUnit, zero falhas) passaram e geraram o JAR 0.9.0. Em 2026-12-09, os GameTests do 1.21.1 passaram com todos os backends (`runGameTestServer -PbackendProfile=all`, 31/31), incluindo as ações do Terminal com rede em memória (via a costura `TerminalAccess`) e um fluxo com blocos nativos de cada backend; os testes JUnit não foram reexecutados nessa data. Seguem sem validação a GUI e o jogo manual (P12).

Porte (2026-12-09): o Forge 1.20.1 e o NeoForge 26.1.2 implementam o mesmo contrato (`common`, container, serviço, sessão, payload e tradução dos adaptadores), com as diferenças de API descritas em [TERMINAL.md](upgrades/TERMINAL.md#diferencas-por-target). As páginas do payload passaram a ser fechadas por tamanho nos três targets (512 KiB por página; entrada acima de 900 KiB não é listada), coberto por `terminalPagingBySize`. GameTests com todos os backends (`runGameTestServer -PbackendProfile=all`): Forge 47/47, NeoForge 1.21.1 32/32 e NeoForge 26.1.2 com 151 cenários exigidos pelo gate, cada um com 15 ou 16 cenários do Terminal (memória e blocos nativos). Os mixins de cliente (deslocamento da GUI, foco da busca) e todo o desenho da GUI não são exercidos pelos GameTests; seguem sem validação em jogo (P12).

### Controles e aparência dos upgrades

`PriorityLinkedStorageUpgradeContainer.toggleSourcePriority` atualiza imediatamente o wrapper local e envia o valor selecionado, capturado antes da construção do pacote, seguindo os setters dos controles nativos (P04/P05/P06/P11). O servidor aplica esse valor pelo guard já existente do menu. Pickup/Magnet continuam avaliando filtros por destino: em `Stored content`, mochila vazia e sem memória para o item recusa a entrada mesmo em Mochila primeiro; um item presente somente na rede segue para ela. Essa semântica foi reconfirmada pelo usuário em 2026-10-30 e não foi alterada.

A aba Feeding expõe o seletor nativo de lista permitida/bloqueada (`FilterLogicControlBase.MatchButton.ALLOW_LIST`) acima dos nove filtros. Reutiliza ícones, tooltips, persistência e pacotes do Sophisticated; controles de fome e ferimento e o rodapé acompanham a altura real da grade. `RemoteFeedingUpgradeContainer` resolve o filtro a partir do wrapper atual após sincronização, preservando o modo e os itens configurados (P05/P06/P11; [FEEDING.md](upgrades/FEEDING.md)). A aparência final e o consumo em jogo ainda exigem validação manual (P12).

Verificação de prioridade/Feeding em 2026-10-30: `gradlew.bat build` passou nos dois loaders, com 65 testes NeoForge sem falhas e 10 GameTests Forge aprovados. As novas regressões cobrem atualização local e pacote de prioridade, reconstrução do estado salvo, filtro Feeding após substituição do wrapper e Pickup/Magnet com inventário Sophisticated real em simulação/execução. Incluem `Stored content` com item na mochila e com mochila vazia; o destino remoto é controlado, sem uma rede montada em mundo. Os JARs 0.2.0 incluem os controles atualizados. Nenhuma validação visual ou gate de rede real foi concluído por esses testes.

A aba Refill reutiliza a grade nativa de itens: cada filtro ocupado mostra o acrônimo verde do destino no próprio slot, e o scroll muda o destino e sincroniza cada passo. Indicador e hit test usam a origem absoluta do `FilterLogicControl` por `FilterSlotGrid`, compartilhado sem dependência de Minecraft; `Slot.x/y` permanece relativo ao menu e não é usado como coordenada de tela. `ItemTooltipEvent` acrescenta destino e instrução ao tooltip normal, limitado à tela/aba aberta e ao filtro sob o cursor, como no Refill original. Prioridade e vínculo ficam abaixo da grade, com o rodapé calculado pela altura do controle. Regressões de geometria e compilação passaram; a correção ainda requer prova visual em jogo (P02/P06/P11/P12; [REFILL.md](upgrades/REFILL.md)).

A aba Alchemy reproduz os controles nativos do Sophisticated Core: oito filtros fantasma de poção em duas colunas, oito botões de condição em pares, três toggles de comparação, estados desabilitados e tooltips nativos. As condições e seus valores padrão vêm das definições nativas, incluindo extensões; `HURT` usa o limiar e o scroll nativos. A prioridade e o vínculo ficam abaixo das quatro linhas de configuração. Ao carregar configurações antigas, a migração mantém os primeiros oito filtros e atributos e descarta o nono, sem tocar em vínculo, prioridade ou reserva (P02/P06; [ALCHEMY.md](upgrades/ALCHEMY.md)).

### Revisão dos fluxos do Remote Pump

Segue [PUMP.md](upgrades/PUMP.md) e P03/P04/P05/P08/P09/P10/P11. O callback nativo entrega o portador para mochila equipada/na mão e `null` para mochila colocada. Pump resolve um jogador real próximo neste último caso, conforme P04, sem dono salvo, autorização offline ou jogador falso. O alcance remoto usa a posição da mochila; autenticação e proteção usam esse jogador.

O mínimo nativo de vazão é 1.000 mB (`PumpUpgradeWrapper.getMaxInOut`, confirmado no JAR fixado). A versão anterior aplicava o limite na direção errada, permitindo menos de um balde e bloqueando baldes e fontes do mundo. O addon mantém o mínimo e limita cada reserva a um balde. Ordem de interação: mãos → mundo → tanks/tubos. Cooldowns: mãos, 3 ticks; handlers/colocação, 20; coleta, `20 × max(1, distância)`; ausência de ação, 40, ou 3 após interação recente com mãos.

`PumpStorageRouter` oferece rede/tanque na ordem configurada dentro da mesma interação. Na entrada, complementa capacidade parcial; na saída, combina apenas a mesma identidade de fluido e componentes. `PumpTransferService` considera `drain(int)` e os fluidos dos tanks, procurando outro candidato quando filtro ou destino rejeitam o primeiro. Simulação não grava reserva. A execução persiste a quantidade real antes de preencher o destino; extrações combinadas persistem cada parcela antes da próxima fonte. Sobra tenta retorno à fonte externa reversível e, quando necessário, permanece no upgrade para recuperação autorizada.

Mãos usam uma cópia de uma unidade e atualizam o recipiente pelo retorno da capability; a própria mochila é excluída por referência/UUID. Coleta do mundo usa busca por largura, raio `distância² < 16`, chunks já carregados e capacidade para um balde inteiro. Colocação usa posições adjacentes exceto acima, aceita ar/fluido corrente e preserva fontes. `FluidUtil.tryPlaceFluid` opera sobre a reserva isolada, incluindo consumo por vaporização. Tanks/tubos resolvem a capability na face oposta à direção da mochila e respeitam a proteção de interação.

O guard de fluidos começa antes de resolver/consultar a rede e também protege a recuperação. O único Mixin desse fluxo envolve o retorno de `BackpackBlockEntity.getExternalFluidHandler` em `GuardedFluidHandler`: consulta, simulação e execução verificam o UUID atual em cada chamada. Assim, um storage bus que já tenha guardado a capability não reutiliza o tanque da própria mochila durante a transferência. O acesso interno ao tanque permanece disponível.

Validação da revisão: `build` com Java 21 e 51 testes passaram (21 específicos de Pump/guard), incluindo baldes NeoForge reais, seis tiers, prioridades, quantidades parciais, componentes, reservas e carregamento da classe nativa com Mixin. O JAR atualizado foi gerado em `build/libs`. O cliente que já estava aberto continua com as classes anteriores até reiniciar; os cenários de interação com redes e mundo em [PUMP.md](upgrades/PUMP.md#8-validação-e-aceitação) permanecem pendentes.

Nos loaders anteriores (NeoForge 1.21.1 e Forge 1.20.1), os itens seguem a [linha visual dos upgrades remotos](design/UPGRADE_VISUALS.md). `ClientModEvents` registra cada item em `LinkedUpgradeAppearance`, que define duas propriedades lidas pelas overrides de `models/item/remote_<função>_upgrade.json`.

- `network`: 0 sem vínculo; 1 AE2, 2 Refined Storage, 3 Tom's Simple Storage, 4 SCC. Seleciona `remote_<função>_upgrade_linked_<backend>`.
- `link_frame`: 1 enquanto a animação toca. Seleciona o modelo `remote_<função>_upgrade_link_canvas`.

No NeoForge 26.1.2, `LinkedModelProperty` expõe o estado em `linked_state`: 0 sem vínculo, 1–4 para os backends anteriores, 5 para Integrated Dynamics e 6 enquanto a animação toca. A avaliação do modelo da hotbar acontece durante a extração da GUI, antes do desenho; por isso a propriedade guarda o quadro solicitado e `RenderFrameEvent.Pre` o envia ao atlas na thread de renderização. A mão pode enviar o quadro diretamente nessa thread. Assim, ambos os modelos podem usar o canvas atualizado sem executar operações de GPU durante a extração da hotbar. A correção foi implementada; a validação visual em jogo continua pendente pelo gate P12.

`EndpointLinkHandler` grava dentro do vínculo `linked_at` (tick do mundo; no Forge, na tag NBT do item, e no NeoForge, no componente de dados personalizado) e, se o item já estava vinculado, `linked_from` (backend anterior). Durante 1,08 s após `linked_at` (tick do mundo mais o tick parcial), uma linha do tempo com easing escolhe um dos 25 quadros da faixa `textures/link_animation/remote_<função>_upgrade/<anterior>_to_<backend>.png`, onde `<anterior>` é `unlinked` ou um backend. Nos nomes dessas faixas, `integrateddynamics` é abreviado para `id` (por exemplo, `id_to_id.png`), para o caminho não ultrapassar o limite de 260 caracteres do Windows. No NeoForge 26.1.2, `LinkedUpgradeAppearance` localiza o atlas de itens por `AtlasIds.ITEMS` (ID de definição `minecraft:items`); `TextureAtlas.LOCATION_ITEMS` é o ID da textura, não a chave aceita por `AtlasManager.getAtlasOrThrow`. O quadro é enviado ao sprite canvas desse atlas só quando muda. O upload usa a origem UV (`getU0`/`getV0`) e as dimensões do conteúdo: `getX`/`getY` apontam para o slot empacotado, antes da margem de um texel do atlas. Escrever no início do slot desloca e recorta o quadro. As fases são: preenchimento do aro (380 ms, ease-in-out cúbico), escurecimento diagonal (280 ms, ease-out cúbico), pausa de 60 ms e recuo do aro (360 ms, ease-in-out cúbico). Os valores espelham `design/upgrade-refresh/timeline.py`.

As faixas ficam fora dos diretórios do atlas e são lidas sob demanda; o cache é refeito quando o atlas é recarregado. Como a troca passa pelo modelo, a animação aparece em slots, na mão e no mundo, sem mistura entre quadros. Só o nível 0 de mipmap é atualizado: a distância, um item caído pode mostrar o canvas desatualizado durante a animação. Duas pilhas do mesmo upgrade animando ao mesmo tempo compartilham o canvas. Vínculos antigos sem `linked_at` não animam, e o desvínculo pela receita não anima.

`design/upgrade-refresh/export_upgrades.py` gera os sprites, os modelos e 20 faixas por item a partir de `design/upgrade-refresh/originals/`.

O cliente iniciou com os três backends opcionais carregados e entrou no mundo configurado `New World`. Isso confirma inicialização, registros e aplicação dos Mixins no processo observado; não confirma uso dos upgrades ou cada operação de storage.

| Backend | Regra mantida | Particularidade |
| --- | --- | --- |
| AE2 | Access point vinculado, nó ativo, energia e alcance nativo. Com AE Infinity Booster, o card do access point vinculado ou de outro access point ativo da grid libera distância (e dimensão, no Dimension Card). Inserção com a identidade do jogador. | O storage é consultado novamente ao simular e inserir. |
| RS | Controller, permissão `INSERT` e `NetworkItemPlayerValidator` nativo para a posição da origem. No Forge 1.20.1 (RS 1.12.4), transmissor ativo da rede na dimensão da origem para itens, fluidos e energia; o Dimension Card do RS Infinity Booster dispensa a checagem. | O controller resolve a rede atual; rede offline não é apresentada como bloco removido. |
| Tom’s | `StorageTerminalBlockEntity.canInteractWith(player, false)`, incluindo terminal sem fio, alcance, dimensão e beacon. | A API de alcance é centrada no jogador. Para a lista de itens, usa-se `NetworkInventory` e seu tracker, evitando o cache assíncrono da GUI do terminal. A inserção pelo terminal não tem simulação pública; a estimativa oferece a quantidade e o motor recupera a sobra real. |

A posição comum da origem é o bloco da mochila colocada, a entidade quando fornecida pelo menu, ou o jogador para uma mochila carregada. O Tom’s continua usando sua validação nativa centrada no jogador; uma validação nativa de posição arbitrária precisa de investigação própria. Não alterar temporariamente a posição do jogador nem duplicar regras de beacon para contornar essa limitação.

Somente o modo de filtro `INVENTORY` consulta o conteúdo do destino. Os modos de permissão e bloqueio usam diretamente os filtros nativos sem enumerar o storage. `SnapshotItemHandler` oferece somente identidades de itens, com componentes preservados, em uma visão de leitura.

## Como adicionar um upgrade

1. Criar o item estendendo `LinkedStorageUpgradeItem`, com um `UpgradeType` próprio e limite por storage. Registrar em `ModItems`.
2. Criar o wrapper estendendo `LinkedStorageUpgradeWrapper`. Implementar as interfaces nativas necessárias à função e reutilizar a lógica de filtro apropriada do Sophisticated.
3. Para ações pela GUI, estender `LinkedStorageUpgradeContainer`, delegar os pacotes de filtro a `handleSettingsPacket` e implementar apenas as ações específicas em `handleAction`. Expor métodos como `requestDeposit()`, mantendo strings de protocolo dentro do container.
4. Criar a aba a partir de `LinkedStorageUpgradeTab`, usar controles Sophisticated e registrar o container em `UpgradeContainerRegistry` e a aba em `ClientModEvents`.
5. Incluir o item em `data/sophisticatedbackpacks/tags/item/upgrade.json`. Herdar `UpgradeItemBase` não substitui essa tag: sem ela, a GUI da mochila pode rejeitar o item antes da interação de servidor.
6. Adicionar receita e traduções. Recursos visuais próprios continuam adiados nesta fase.
7. Testar a lógica específica e executar os cenários de integração abaixo. Manter o ID e os componentes persistidos estáveis ao refatorar.

Upgrades passivos devem usar interfaces como `ITickableUpgrade` e os cooldowns do Sophisticated. Seu contexto vem do callback nativo; não fabricar um menu aberto. A conexão e a proteção contra ciclos continuam sendo serviços compartilhados.

Ao implementar extração ou fluidos, acrescentar contratos para as operações reais necessárias. Evitar métodos de funcionalidades ainda inexistentes em todos os adaptadores ou respostas que afirmem sucesso sem suporte.

## Como adicionar um backend

Implementar `StorageAdapter` e `StorageTarget` em classes isoladas. Adicionar uma única construção condicional no registro de adaptadores instalados e declarar a dependência opcional nos metadados. Usar o mesmo backend ID no registro e no vínculo. Acrescentar nome traduzido, regras de infraestrutura e testes de ausência da dependência.

Código comum e cliente não devem importar classes do novo mod. Alcance, energia, dimensão e permissão precisam ser validados pelas APIs nativas antes de devolver uma conexão acessível. Nenhum adaptador deve solicitar carregamento de chunks.

## Verificação

Na raiz, `gradlew.bat build` coordena `buildAll` dos quatro targets; `checkAll` executa a base comum, as suítes preservadas e os perfis 26.1.2 e 26.3. Comandos locais e gates estão em [MULTILOADER.md](MULTILOADER.md). No 1.21.1, a suíte JUnit padrão usa o [suporte oficial de testes do ModDevGradle](https://github.com/neoforged/ModDevGradle#unit-testing-with-junit), com Sophisticated Core e Backpacks no runtime de testes e sem os backends opcionais; `-PsccTests` executa separadamente o contrato SCC. Redes reais via GameTests estão no target 26.1.2; o harness 1.21.1 de Integrated pertence à fase 1.

As suítes cobrem vínculo legado, dados malformados e independentes de backend; filtros nativos de permissão, bloqueio, inventário e componentes; transferências parciais, rejeição, extração parcial, recuperação e contagens extremas; proteção de reinserção na origem e composição dos filtros de IO; e inicialização do registro sem os mods de storage.

A POC anterior teve os três backends e seus alcances confirmados em jogo pelo usuário. A refatoração precisa desta regressão em jogo antes de publicação:

- [ ] Instalar o upgrade e depositar imediatamente, sem fechar a mochila; remover e reinstalar na mesma sessão.
- [ ] Confirmar que o texto muda para sem vínculo após desvincular e que um novo vínculo substitui o anterior.
- [ ] Usar mochila carregada e colocada, incluindo os filtros nativos e a preservação de componentes.
- [ ] Tom’s: primeiro depósito com filtro por conteúdo após recarregar o mundo, sem abrir antes a GUI do terminal; validar terminais nas orientações horizontal, superior e inferior.
- [ ] Em cada backend, repetir fronteiras de alcance, amplificadores, falta de energia, destino removido, chunk descarregado, capacidade parcial e permissões.
- [ ] Expor a mochila colocada à mesma rede de destino: seus itens não devem circular de volta nem gerar um relato falso de depósito.
- [ ] Combinar o upgrade com filtros nativos de entrada e outras funções de inventário; conferir que a entrada normal volta após a operação.
- [ ] Conferir instalação no slot, GUI e ações em servidor dedicado; testar cada backend isoladamente e os três juntos.

Os testes de núcleo carregam mods e APIs reais, mas não substituem as interações de cliente ou uma rede montada em mundo.

## Consolidação do Deposit e desvínculo compartilhado

As oito receitas de criação em `data/sophisticated_backpacks_digital_storages_expansion/recipe/remote_*_upgrade.json` usam `minecraft:crafting_shaped` e o padrão `EDE / DUD / R R`, conforme [P07](UPGRADES.md#P07): E = pérola do Ender, D = diamante, U = upgrade Sophisticated avançado correspondente e R = pó de redstone. Cada receita produz um upgrade remoto. Os ingredientes centrais foram conferidos nas receitas do JAR fixado do Sophisticated Backpacks.

Deposit mantém nove filtros nativos, ID e componentes da POC. O conflito com `DepositUpgradeItem` básico/avançado usa `UpgradeConflictDefinition`, inclusive a mensagem para a ordem inversa de instalação, sem Mixin. Deposit conecta com autorização de inserção; os adaptadores também recebem requisitos independentes de extração para Restock, Refill, Feeding e Alchemy.

A aba oferece Depositar e um resumo compacto da rede. Dimensão e coordenadas aparecem no tooltip do resumo; o item mostra o endereço no modo de tooltip avançada. O feedback de vínculo é curto. Não existe ação de desvínculo via GUI ou pacote legado.

`UnlinkUpgradeRecipe`, registrada por `ModRecipes`, aceita somente um slot ocupado por qualquer `ManuallyLinkedUpgrade` vinculado nas grades 2×2/3×3. Copia uma unidade e remove somente `remote_storage_link`, preservando componentes, filtros, grade de crafting e nome. Aceita também dados de vínculo malformados para permitir sua limpeza. Itens sem vínculo e ingredientes extras não produzem resultado. `canChangeBinding` permite bloquear o desvínculo e a troca de endpoint quando houver reservas pendentes, conforme P09.

Estas alterações ainda precisam de validação visual e operacional em jogo; não constituem conclusão dos gates P12.

Verificação desta consolidação: `compileJava processResources` concluídos com Java 21, sem executar testes. Permanecem dois avisos de depreciação preexistentes em `ClientModEvents`. GUI, receita, conflitos nas duas ordens e regressão nas três redes aguardam validação em jogo.

## Variantes de cor de mochila por rede (NeoForge 1.21.1, 26.1.2, 26.3 e Forge 1.20.1)

`BackpackVariantRecipe` (`recipe/`, serializer `backpack_variant` em `ModRecipes`) recolore uma mochila Sophisticated ao combiná-la com um item marcador, em qualquer posição da grade 2×2/3×3. Aceita exatamente uma `BackpackItem` e um marcador; qualquer outro item, duas mochilas ou dois marcadores não produzem resultado.

O fluxo é o mesmo da `BackpackDyeRecipe` original: o resultado é `copyWithCount(1)` da mochila de entrada e somente os componentes de cor são regravados por `BackpackItem.setColors` (opacidade tratada pelo próprio Sophisticated). UUID de conteúdo, upgrades, nome e demais componentes, inclusive de outros addons, permanecem intactos; nenhum dado de armazenamento é lido ou movido. O ingrediente consumido é a própria mochila, como nas receitas de dye e de tier do Sophisticated.

Cada variante é um valor do enum `BackpackVariant` (`variant/`), que guarda o par de cores reservado, e uma receita JSON (`recipe/backpack_variant_<rede>.json`) com `ingredient`, `variant` e `neoforge:conditions` `mod_loaded`, para não exigir a rede ausente. Variantes atuais, cada uma só ativa quando seu mod está carregado (o `modId` do enum alimenta a condição da receita, que é validada por teste, e a troca de textura no cliente via `BackpackVariant.isAvailable()`):

| Variante | Mod | Marcador | Principal | Detalhe |
| --- | --- | --- | --- | --- |
| `ae2` | `ae2` | `ae2:fluix_crystal` | `#6B46A8` | `#2B1F45` |
| `rs` | `refinedstorage` | `refinedstorage:raw_advanced_processor` | `#3D7FC4` | `#16304F` |
| `toms` | `toms_storage` | `toms_storage:inventory_connector` | `#A6763F` | `#3B2813` |
| `scc` | `scc` | `scc:storage_connector` | `#E0A71E` | `#5A3A06` |
| `id` | `integrateddynamics` | `integrateddynamics:crystalized_menril_chunk` | `#2FB8CC` | `#0F3F48` |

A variante `id` (menril cristalizado ciano, `design/backpack-promo/paint_id.py`) está registrada nos três targets, como cosmético separado do backend. Reutiliza as três texturas compartilhadas e a mesma paleta, com receita condicional a `integrateddynamics`; o catálogo criativo e o JEI a incluem pelo enum, quando o mod está carregado. No 26.1.2, o ingrediente é uma string; no Forge 1.20.1, o build converte a receita do 1.21.1 para `recipes/` e `conditions` do Forge.

As cores são reservadas por variante e só servem de identidade e de aparência de contingência. Sem o mod, a mochila mantém o conteúdo e volta ao visual tingido padrão.

### Aparência (cliente)

A identidade da variante é o par exato de cores: nenhum componente novo é gravado. Tingir de novo a mochila muda as cores e a aparência volta ao padrão do Sophisticated.

A geometria e os UVs são os do modelo do Sophisticated; o Blockbench (`design/backpack-promo/`) só troca as texturas `cloth`, `border` e `clips`, que ficam em `textures/block/backpack_variant/<variante>_<camada>.png` (128×128, atlas de blocos). O Sophisticated só permite trocar `clips` por JSON e aplica tint nas demais camadas, então dois Mixins client (`mixin/client/`) pós-processam o `BackpackBakedModel` sem substituí-lo nem embrulhá-lo (o Sophisticated usa `instanceof` nele para forma e item de exibição): `BackpackVariantQuads` troca o sprite dos quads de cloth, border e clips, remapeia os UVs proporcionalmente e zera o `tintIndex`; os demais quads (tanques, bateria, módulos) não mudam. O resultado é cacheado por quad.

Item (inventário, mão, chão, vestida) lê a variante do `ItemStack` em `BackpackItemOverrideList.resolve`, que precede todo desenho; o bloco colocado recebe a variante no `ModelData` (`BackpackBakedModel.getModelData`, cores do `BackpackBlockEntity`).

### Porte para Forge 1.20.1

O Forge 1.20.1 reaproveita as texturas e a lógica de identidade, com estas diferenças:

- **Variantes:** AE2, RS, Tom's e Integrated Dynamics. O SCC não tem versão Forge 1.20.1, então sua variante e receita não existem nesse target (o `prepareSharedForgeResources` a exclui e o `verifyForgeResources` falha se ela for empacotada). O verificador exige a receita `id`, sua condição de presença do Integrated Dynamics e o marcador de menril cristalizado.
- **Receita:** `BackpackVariantRecipe` usa a API 1.20.1 (`CustomRecipe(id, categoria)`, `CraftingContainer`, serializer com `fromJson`/`fromNetwork`/`toNetwork`) e grava as cores por `BackpackItem.setColors`, o mesmo método que o `setColors` do wrapper do Sophisticated chama. Nesta versão as cores ficam como RGB sem alpha em `clothColor`/`borderColor` na tag do item.
- **Recursos:** as receitas vêm do diretório do 1.21.1 e são convertidas no build. Além de `recipe` → `recipes` e `result.id` → `result.item`, a chave `neoforge:conditions` vira `conditions` (a chave de condição do Forge 1.20.1; `forge:conditions` é ignorada e faz a receita tentar carregar sem o mod), e o ingrediente do Tom's passa a `toms_storage:ts.inventory_connector`, o ID dessa versão.
- **Renderização:** os mesmos dois mixins client, porque o Sophisticated 1.20.1 usa o mesmo `BackpackDynamicModel` do 1.21.1. O método `resolve` do `ItemOverrides` aparece como `m_173464_` no JAR do Sophisticated em produção; o mixin aceita os dois nomes (`require = 1`).
- **Verificação:** três GameTests novos (`BackpackVariantGameTests`: preservação de tags, casamento da grade e receitas só com seus mods) passaram no perfil mínimo, com os 16 GameTests do target. O `verifyForgeResources` passou e o cliente de desenvolvimento com AE2, RS e Tom's carregou o mundo sem erro no log. O `buildAll`/`check` completo, o `verify-forge-production-jar` e o visual em jogo seguem pendentes.

### Porte para 26.1.2

O 26.1.2 compartilha o enum, as texturas e a regra de identidade, mas a renderização do Sophisticated mudou (item model com tints no JSON, `BlockStateModel` dinâmico, quads imutáveis), então os ganchos são outros, ainda sem substituir o modelo:

- **Item e vestida:** `BackpackItemModelMixin` envolve a chamada `BlockStateModel.getQuads(ItemDisplayContext)` em `BackpackItemModel.update` e aplica a variante lida do `ItemStack`. A mochila vestida também passa por `ItemModelResolver.updateForTopItem`, portanto usa o mesmo caminho.
- **Bloco colocado:** `BackpackBlockStateModelMixin` envolve `collectParts`, lê as cores do `BackpackBlockEntity` e embrulha só as partes adicionadas por esse modelo.
- **Quads:** `BackpackVariantQuads` recria o `BakedQuad` (record) com o sprite do atlas de blocos, UVs remapeados proporcionalmente por `UVPair` e `tintIndex = -1`, com cache por quad.
- **Receita:** `BackpackVariantRecipe` usa a API 26.1.2 (`CustomRecipe` sem categoria, `assemble(CraftingInput)`, `RecipeSerializer` por registro, ingrediente como string no JSON). O `setColors` do Sophisticated 26.1.2 não força alpha, então a receita grava as cores como ARGB opaco, igual aos padrões e ao resultado de dye do Sophisticated.

Verificação 26.1.2: `BackpackVariantRecipeTest` (6 testes, perfil `none`) passou, e o cliente de desenvolvimento com `-PbackendProfile=all` carregou o mundo com 2807 recipes, sem erros no log e com os dois mixins aplicados (`defaultRequire = 1`). O visual (item, vestida, bloco, com tanque/bateria) e o crafting em jogo seguem pendentes, assim como a execução completa de `check`/`buildAll` e do CI desta matriz.

Verificação: `BackpackVariantRecipeTest` cobre preservação de todos os componentes exceto as cores, casamento da grade, round-trip do codec, e, para cada variante, cores únicas, texturas presentes e receita condicional ao seu `modId`; `build` completo com testes passou. O cliente de desenvolvimento com os quatro mods carregou 2555 recipes (2552 + 3 novas) sem nenhum erro no log, o que confirma que os quatro itens marcadores resolvem. Receita em jogo (carregamento do datapack condicional, resultado no crafting e sincronização cliente/servidor), o visual das texturas (item, chão, vestida e bloco colocado, com e sem tanque/bateria) e a exibição em visualizadores de receita (JEI não lista receitas customizadas) estão pendentes. A conferência visual e o crafting em jogo valem para os três targets.

## SCC backend (NeoForge only)

The eight universal upgrade paths now include the optional SCC 1.5.3 adapter. See [SCC integration](integrations/SCC.md) for exact coverage, native permissions, virtual decompression, component limits and outstanding runtime acceptance. This is implementation status, not gameplay validation.

## Integrated Dynamics — implementação e registros históricos

P01–P04/P11/P12: o [plano aprovado](integrations/INTEGRATED_DYNAMICS.md) e os registros das fases [1](integrations/INTEGRATED_DYNAMICS_PHASE_1.md) e [10](integrations/INTEGRATED_DYNAMICS_PHASE_10.md) orientam o piloto NeoForge 1.21.1 e o porte Forge 1.20.1. Cada target tem manifesto próprio de seis JARs; `verifyIntegratedDependencies` precede a compilação. No Forge 1.20.1, os JARs auditados fornecem `compileOnly`; `modRuntimeOnly` resolve os arquivos fixados e ModDevGradle remapeia SRG para nomes oficiais no client. O client usa por padrão `legacy-integrated`, com os seis módulos Integrated junto com AE2, RS e Tom's; checks e testes usam `none` por padrão e aceitam perfil explícito. As dependências não são embutidas.

`StorageAdapterRegistry` constrói `IntegratedDynamicsStorageAdapter` somente com Dynamics **e** Tunnels carregados. `IntegratedDynamicsLinkDiscovery` inspeciona hosts multipart, recusa cabo puro e percorre membros da rede nativa. Prefere o Omni no bloco clicado; demais candidatos são ordenados por dimensão, X/Y/Z e face. Cada candidato exige mundo/chunk já disponível, host e rede atuais, grupo Omni configurado/ativo, estado habilitado e validadores nativos, incluindo simulação de energia. Nenhuma busca carrega chunks.

`IntegratedDynamicsAccessPolicy` revalida jogador real elegível, proteção no mundo do endpoint e o Omni naquele bloco. Não exige terminal portátil, não acrescenta raio e não procura outro bloco quando o endpoint salvo falha. `EndpointLinkHandler` e `EndpointBinding` conservam protocolo e representação backend/dimensão/posição; tentativas sem target autorizado preservam o vínculo anterior. No Forge 1.20.1, `connectForBinding`/`canBind` permite validar a infraestrutura sem exigir interfaces de recursos; `canAccess` mantém a exigência de capacidade por operação. Nenhum objeto nativo é persistido.

A [fase 2](integrations/INTEGRATED_DYNAMICS_PHASE_2.md) acrescenta `IntegratedDynamicsFluidStorageAdapter` e os contratos de itens. `canBind` continua validando infraestrutura independentemente de haver interfaces de recursos. `canAccess` exige a capacidade de itens; `isReachable` de itens verifica o vínculo e a versão de fluidos exige a capacidade nativa correspondente; os filtros de cada identidade são aplicados pelo canal nativo em cada consulta/inserção/extração. Todos os métodos revalidam o endpoint e o jogador, inclusive em targets já obtidos. Não há cache de rede no wrapper nem mudança de persistência.

Inserção usa `getChannel(WILDCARD_CHANNEL)` e mantém os interceptadores nativos, limites, prioridades e sobras. Consulta e extração dirigida usam `IngredientChannelPositioned` do JAR fixado, também com wildcard: o índice assíncrono do canal agregado pode estar vazio antes de abrir um terminal ou após um guard. Esse canal nativo faz busca dirigida por identidade nos storages posicionados, com os mesmos filtros de visão/extração, prioridades, limites e proteção de reentrância. Nenhum adaptador acessa inventários físicos diretamente. Snapshots agregam com `IngredientCollectionPrototypeMap.prototypeIterator`, preservando componentes e quantidades `long`, sem simular extração para consultar presença. O resultado da execução, e não a estimativa, determina a transferência.

Fluidos usam identidade completa e mB; pedidos reais são limitados à representação `int` do `FluidStack`, e extrações de itens respeitam o máximo da stack. Os guards existentes continuam envolvendo as operações dos upgrades; o canal nativo alcança os handlers externos protegidos mesmo quando já estão em cache. Exceções nativas propagam sem restituição integral ou repetição no adaptador.

O piloto acrescenta o quinto estado visual em ciano Menril e marca superior de dois pixels, traduções EN/PT-BR e todas as transições. Forge 1.20.1 reaproveita os mesmos recursos e overrides sem remover estados; o aceite geral em jogo foi comunicado pelo usuário em 2026-11-25. O gerador escreve por target e reaproveita `shared`. A variante cosmética Integrated também existe no Forge, conforme a seção de receitas deste documento. Os gates históricos abaixo não substituem o aceite geral comunicado pelo usuário.

O source set `gameTest` contém exclusivamente o mod de fixtures. Perfis explícitos exercitam servidor nativo e JUnit com relatórios separados, remoção do XML/summary anterior e gate por nomes obrigatórios, unicidade, falhas e skips. Um Mixin somente de teste filtra holders de terceiros antes do carregamento: NeoForge 1.21.1 filtra namespaces tarde demais e fixtures de compatibilidade RS do Integrated referenciam RS mesmo quando ausente. Esse Mixin, fixtures e APIs Cyclops ficam fora do JAR, conferido por `verifyIntegratedJar`. `common` reúne somente contratos independentes de Minecraft; o port 26.1.2 está descrito abaixo; Forge 1.20.1 agora possui adaptadores, perfis opcionais, manifesto de dependências e recursos visuais Integrated. Os perfis de teste Forge agora carregam os módulos nativos; as evidências atuais estão no relatório consolidado.

## Stored content — correção de 2026-10-30

P03/P05/P06/P08/P10/P11: Pickup e Magnet avaliam conteúdo separadamente por destino: a rede usa identidades presentes no backend; a mochila conserva o filtro nativo, incluindo memória. Prioridade oferece somente a sobra ao destino seguinte, que precisa aprovar seu próprio filtro. A consulta de presença em StorageTarget não exige extração nem usa simulação de extração; comparações reutilizam stackMatchesFilter e só restringem por tipo no modo ITEM. As consultas são transitórias, sem cache entre operações.

Restock inicializa INVENTORY apenas quando não há configuração salva; reconstrução não sobrescreve ALLOW/BLOCK. Containers de Pickup/Magnet consultam o wrapper atual após sincronização. Deposit continua comparando com conteúdo da rede; Restock usa o snapshot inicial da mochila. No Forge, a consulta do Deposit passa a ocorrer dentro do guard.

A ausência de transferência manual relatada em Tom’s/SCC ainda exige reprodução com rede real. Testes isolados de filtro não comprovam descoberta da topologia, sincronização da GUI ou permissões em mundo. Validar os três modos, reabertura/reinstalação/reinício, conteúdo somente em cada destino, memória, componentes, ambas as prioridades e redes cheias/offline. Gates de jogo de P12 permanecem abertos; publicação no portal continua adiada conforme o plano SCC.

Verificação desta correção: `gradlew.bat build` passou em ambos os loaders; suíte NeoForge com 61 testes e zero falhas, incluindo sete regressões novas de filtros, persistência, prioridades/sobras e snapshot manual. GameTests existentes do Forge executados pelo build. JARs 0.2.0 gerados nos diretórios de build de cada loader. Isso não valida redes reais ou GUI; o sintoma manual relatado permanece sem reprodução em mundo.

## Contratos específicos de 26.1.2

P01/P04/P06/P08–P12 e os nove planos individuais orientam o target. `LocalItemAccess` e `LocalFluidAccess` delimitam operações locais transacionais antes de chamadas remotas imediatas. `ResourceSnapshots` é uma visão nativa somente de leitura para filtros por conteúdo. `TransactionalItemBuffer` e `PickupReservation` reservam a coleta no journal da transação chamadora e só a entregam após commit. `GuardedFluidResourceHandler` protege capabilities nativas já em cache.

Receitas usam ingredientes 26.1.2, NBT usa getters opcionais com validação de tipos, e Crafting consulta o `RecipeManager` do servidor. A exceção S2C aprovada transmite somente o catálogo paginado por sessão. A UI usa `GuiGraphicsExtractor` e os novos eventos de entrada; o visual de vínculo usa definições de item com propriedade de range registrada e upload no atlas de itens. Detalhes e gates: [porte 26.1.2](PORT_26_1_2.md).

No adaptador Tom’s 26.1.2, `NetworkInventory.getAccess` resolve a visão nativa. O tracker é inicializado com `getChangeTracker` antes da primeira operação, sem depender de abrir o terminal. Snapshots de inventários agregados percorrem os trackers filhos nativos para observar mudanças no mesmo tick; inserção/extração continuam passando por `pushStack`/`pullStack` do terminal. Filtros nativos não são contornados. Falhas externas de Pickup com resultado incerto mantêm a reserva persistida em quarentena e bloqueiam repetição automática.

P04/P08/P10 em 26.1.2: o contexto Pickup consulta capacidade antes de o handler nativo abrir a transação raiz, usando o mesmo provedor de mochilas, opção de mochila vestida e resolvedor de hosts vinculados do Sophisticated. O callback revalida acesso/filtro e limita a reserva à capacidade estimada e à oferta; a entrega continua após commit. No Tom’s, a estimativa usa a visão transacional nativa com abort e a execução continua pelo terminal. Redes e mochilas cheias preservam a entidade original nos cenários nativos de capacidade finita.

A entrega Pickup grava o marcador de operação em andamento antes de cada destino imediato e grava a sobra conhecida após o retorno. Se a sessão termina com esse marcador salvo, a reconstrução não reenvia automaticamente a reserva. Exceções de recuperação mantêm o último checkpoint em quarentena e são registradas sem interromper o callback que atualiza a entidade original. Isso não promete atomicidade de persistência entre storages distintos (P08/P09).

Correção da hotbar no NeoForge 26.1.2 (P07/P12): atualizar o atlas de texturas não invalida a imagem pronta mantida por GuiItemAtlas. LinkedUpgradeGuiAnimationMixin marca ItemStackRenderState como animado somente durante a transição e somente para LinkedModelProperty. Isso faz o cache da GUI redesenhar o canvas a cada frame; ao terminar, o ícone estático volta a ser reutilizado. A correção anterior de upload, isoladamente, não resolveu a hotbar, conforme reprodução do usuário. Validação visual desta correção permanece pendente.

## Contratos específicos de 26.3

P01–P12 e os 13 planos individuais orientam o target, que parte do código 26.1.2 e o altera só onde a plataforma mudou. Plano, mudanças levantadas e evidências: [porte 26.3](PORT_26_3.md).

- **Fachadas locais (P08):** o NeoForge removeu `IItemHandler`, `IFluidHandler` e as classes associadas. `storage/ItemSlots` e `storage/FluidTanks` são contratos próprios com a mesma semântica síncrona; `LocalItemAccess`, `LocalFluidAccess`, `WorldFluidSource` e `HeldFluidContainer` os implementam sobre `ResourceHandler`, e cada transação fecha antes de uma chamada ao backend.
- **Entrada:** a janela passou de GLFW para SDL. Os botões do mouse são 1 (esquerdo) e 3 (direito), e as teclas são scancodes. `client/MouseButtons` é o único lugar que traduz esses números; nenhum widget compara literais.
- **Configuração:** a config de servidor usa `ModConfig.Type.SYNCED`, que substituiu `SERVER`. A mudança também vale para os mods da Cyclops, cujo consumo de energia passa a ser lido ao iniciar o servidor.
- **Backends ausentes (P02/P07):** não há adaptador de Refined Storage ou SCC. Vínculos existentes são preservados e respondem `BACKEND_MISSING`; os índices visuais, texturas e traduções continuam, e as receitas de variante desses mods ficam inativas por `mod_loaded`. `EnergyStorageAdapterRegistry` não consulta Applied Flux, então o Battery no AE2 usa só a energia da rede.
- **Verificação:** além de JUnit, GameTests e reinício, `ClientSmoke` (source set `gameTest`, fora do JAR) abre o cliente com todos os backends, injeta mouse, teclado e texto na fila de eventos do SDL e confere cliente, servidor integrado e pixels desenhados.

## Integrated Dynamics em NeoForge 26.1.2

P01–P12: [registro do port](integrations/INTEGRATED_DYNAMICS_26_1_2.md) descreve os adaptadores transacionais de itens/fluidos, revalidação de energia sob transação de Pickup, isolamento opcional, perfis e verificações. Preserva vínculo Omni, wildcard, filtros e interceptadores nativos. O canvas visual passa de 5 para 6; Integrated ocupa 5. O source set junitSupport cria os mundos ausentes do servidor efêmero antes do evento de início; esse código e as fixtures são excluídos da distribuição. O usuário solicitou apenas validação automatizada nesta rodada, além de iniciar o client.

## Conservação da coleta — F01, 2026-11-25

P05/P08/P09/P10: Magnet nos três targets e Pickup imediato registram a custódia no item antes de entregar e persistem a sobra conhecida após cada destino. Uma exceção conserva a última parcela em quarentena, interrompe o fallback e devolve controle ao fluxo que reduz a entidade. A parcela incerta não fica disponível no drop nem é reenviada automaticamente; troca/desvínculo ficam bloqueados e a tooltip informa a pendência. O Pickup transacional de 26.1.2 mantém seu journal nativo. Isso preserva filtros, prioridade e os dados anteriores, sem prometer atomicidade entre storages e salvamento.

## Checkpoints de preenchimento — F02, 2026-11-25

P05/P08/P09/P10: nos três targets, preenchimento e recuperação persistem a sobra após cada destino e marcam IN_FLIGHT antes de cada chamada imediata. Uma exceção deixa somente a última sobra conhecida em quarentena; ticks seguintes não a reenviam, inclusive após reconstrução do wrapper. A transferência retorna ao chamador para que o recipiente já drenado seja atualizado. RESERVED/RECOVERING existentes e o limite de 1.000 mB continuam válidos. A quarentena não autoriza restituição integral.

## Custódia do depósito — F03, 2026-11-25

P08/P09/P10: Deposit persiste a oferta realmente extraída antes da inserção nos três targets. Registra cada sobra conhecida, inclusive na restauração por slot e no fallback do jogador. Falha comprovadamente sem commit permite recuperação síncrona; resultado desconhecido conserva a última oferta em quarentena, interrompe o pedido e bloqueia novas transferências/troca/desvínculo. A operação normal continua sem reserva duradoura; a exceção aprovada pela auditoria F03 mantém somente os dados necessários à resolução, sem refund integral de commits desconhecidos.

## Continuação de abastecimento — F04, 2026-11-25

P03/P08/P10/P11: um clique continua cada identidade enquanto houver estoque e capacidade. Cada oferta respeita o máximo nativo da stack, revalida instalação/acesso e calcula novamente o espaço. O pedido é síncrono, com orçamento global de 1.024 lotes; ao esgotá-lo, informa que outro clique continua. Não há tarefa persistida entre ticks. Identidades elegíveis permanecem congeladas antes da primeira inserção e sobras usam custódia/checkpoints, sem reenviar resultados incertos.

## Consultas direcionadas e fontes adiadas — F06, 2026-11-25

P03/P08/P11: os três targets expõem consulta seletiva por tipo. Integrated filtra variantes antes de agregá-las, preservando todas as identidades elegíveis e suas contagens long completas, mesmo com needed=1. Presença continua com saída antecipada. As fontes dos upgrades são snapshots locais à operação e a secundária só é consultada quando a iteração chega a ela; candidato visível sem extração mantém o fallback. Crafting pode materializar ambas quando precisa comparar alternativas. Refill restringe por tipo somente no modo ITEM. Nenhuma rede ou autorização é cacheada no wrapper.

Verificação F06: common:test e check/full dos três targets passaram (29 GameTests Forge, 13 no 1.21.1, 33 no 26.1.2), incluindo contagens long com needed=1 e fallback. Amostra única de 4.096 variantes, snapshot completo / consulta direcionada: Forge 13.260,8 / 0,60 ms; 1.21.1 5,14 / 0,85 ms; 26.1.2 6,24 / 1,71 ms. Não é medição de TPS nem comparação controlada antes/depois; consultas amplas continuam necessárias quando não há tipo conhecido ou quando a operação precisa comparar todas as alternativas.
## Membership Omni após recarga — R01, 2026-11-25

P02/P03/P11: os três targets exigem que a posição/face exatas do Omni constem no grupo nativo carregado. Forge e 1.21.1 deixam de usar `isAddedToGroup` como autoridade: a desserialização nativa recria esse marcador transitório sem remover necessariamente a posição de `LOADED_GROUPS`. O novo cenário serializa e desserializa o host real entre duas operações, verifica a autorização e continua recusando outro grupo e estado desabilitado. A reprodução falhou no 1.21.1 antes da correção; isso comprova a janela de recarga exercitada, sem afirmar que todo reinício falhava.


Verificação R01: 30 GameTests Forge e 14 GameTests 1.21.1 passaram no perfil full, incluindo a reprodução de desserialização e as recusas por grupo/estado. O 26.1.2 já usava a associação exata nativa.
## Limpeza de posições nativas — R02, 2026-11-25

P03/P08/P10: a falha injetada em um storage real reproduziu a posição bloqueada no 26.1.2 antes da correção. As pontes de itens/fluidos abrem `IntegratedPositionScope`; um Mixin opcional registra exclusivamente os `disablePosition` adquiridos por chamadas nativas dentro desse escopo. `enablePosition` conhecido retira o registro; o `finally` da ponte libera apenas registros próprios ainda ativos. Bloqueios anteriores e escopos externos permanecem intactos, inclusive com chamadas aninhadas. Os descritores de todos os overloads são explícitos para cada API fixada. O addon não limpa globalmente o estado da biblioteca nem altera seus JARs.

Verificação R02: perfis full passaram com 31 GameTests Forge, 15 no 1.21.1 e 34 cenários obrigatórios do addon no 26.1.2. O caso exige liberação após exceção, manutenção de bloqueio alheio e inserção posterior bem-sucedida. `check/none` 26.1.2 confirmou a ausência opcional. A proteção cobre chamadas pela ponte do addon; não declara corrigidas chamadas independentes de outros mods.


## Retorno de consumíveis — R03, 2026-11-25

P05/P08/P09/P10: Feeding/Alchemy registram a sobra de cada retorno remoto, slot local e recuperação do jogador. IN_FLIGHT pausa resultados desconhecidos após falha ou recarga, preservando os formatos e estados anteriores. Hooks de início/fim também marcam a fase antes da chamada: uma exceção não permite devolver automaticamente alimento já possivelmente consumido nem repetir efeitos. Alchemy retorna a USING somente após um início conhecido, mantendo a recuperação normal de um uso interrompido; recipientes são recursos separados do consumível original. Conclusões normais limpam somente sua reserva. A tooltip indica a quarentena.

Custódia de stacks ampliadas: as reservas de itens, Feeding e Alchemy serializam a identidade com quantidade unitária e mantêm a quantidade real em um campo int separado. Isso evita o limite do Count em NBT Forge e dos codecs de stacks. Dados anteriores sem esse campo continuam usando a contagem codificada. Regressões com 16.384 itens/recipientes passaram nos três runtimes, incluindo serialização nativa do upgrade e preservação da quarentena.

Falhas de checkpoint após entrega conhecida são capturadas pelo contrato comum e rearmam IN_FLIGHT antes de devolver controle ao chamador. A regressão injeta falha de salvamento depois de 16 itens aceitos: o restante de 48 continua na reserva, o segundo destino não é chamado e a atualização da origem conclui sem exceção. common:test e as regressões nos três runtimes passaram; Forge none confirmou também o isolamento opcional.


## Vínculo e diagnósticos da custódia — 2026-11-25

P02/P08/P09/P11: especializações Pickup/Pump combinam suas reservas próprias com a custódia genérica da classe base antes de permitir troca ou remoção do vínculo. Uma regressão percorre todos os nove itens universais nos três runtimes e exige recusa durante a custódia. Exceções de entrega registram backend, dimensão/posição e etapa, sem despejar NBT, componentes ou inventário. O registro ocorre na falha; o estado incerto pausa novas tentativas, evitando repetição a cada tick. Imports explícitos e overrides declaram os contratos por target; APIs Minecraft/Cyclops continuam fora de common.

No perfil Forge com Tom’s 1.7.1, uma fixture exclusiva de teste evita avaliar seu supplier de cliente no servidor dedicado antes da validação de referências de desenvolvimento do Forge. Esse ramo já é ignorado em produção. A execução no lado correspondente e os JARs nativos são preservados; a fixture não acompanha o artefato distribuído.

## Remote XP Pump — implementação (2026-12-02)

P01–P12 e [XP_PUMP.md](upgrades/XP_PUMP.md): `remote_xp_pump_upgrade` implementa transferência de XP jogador ↔ fluido (`20 mB/XP`) e reparo de Mending nos três targets (`1.21.1/neoforge`, `1.20.1/forge`, `26.1.2/neoforge`), usando `XpTransferPlanner` em `common` (sem dependências Minecraft).

- **Sem uso de `PumpFluidHandlerFacade`:** como ações manuais (`storeLevels`, `storeAll`, `takeLevels`, `takeAll`) e reservas não possuem teto de `1.000 mB`, `XpPumpService` opera diretamente sobre `FluidStorageTarget` (`long` mB) e handler local (`IStorageFluidHandler` em 1.20.1/1.21.1; `LocalFluidAccess.of(...)` em 26.1.2), fatiando em lotes múltiplos de `20 mB` até `1_000_000_000 mB`.
- **Combinar primeiro ao armazenar:** `storeIntoRemote` / `storeIntoLocal` ordenam fluidos compatíveis com `ModFluids.EXPERIENCE_TAG` já presentes por quantidade decrescente antes de usar `ModFluids.XP_STILL` para o restante ou quando não houver fluido compatível.
- **Custódia e quarentena:** `XpFluidReservation` persiste unidade do fluido (`amount = 1`), `amount_mb` (`long`), `remote_origin` e estado (`RESERVED`, `RECOVERING`, `IN_FLIGHT`), bloqueando `canChangeBinding` enquanto pendente. `FluidTransferGuard` envolve todas as operações para impedir autoprocessamento via tanque externo da mesma mochila.
- **Diferenças de plataforma isoladas nos targets:** Forge 1.20.1 persiste controles via `NBTHelper` (`"direction"`, `"level"`, `"levelsToStore"`, `"levelsToTake"`, `"mendItems"`) e detecta Mending por `Enchantments.MENDING`; NeoForge 1.21.1 e 26.1.2 usam `ModCoreDataComponents` e `EnchantmentEffectComponents.REPAIR_WITH_XP`; em 26.1.2, Mending grava a durabilidade de volta no slot de equipamento transacional via `InventoryHelper.set(...)`.
- **Verificação automatizada:** `common:test`, NeoForge `1.21.1` (`check` com `verify-jar.mjs` de 10 upgrades e `check -PbackendProfile=full` com 16 GameTests), Forge `1.20.1` (`check` com 17 GameTests, `check -PbackendProfile=full` com 32 GameTests, `verifyForgeResources`, `verifyForgeProductionJar` e `verify-jar.mjs` de 10 upgrades) e NeoForge `26.1.2` (`test` com 106 JUnit tests e `check -PbackendProfile=all` com 126 GameTests em redes reais incluindo `xp_pump` / `xp_pump_backpack_first`, 7 testes `runRestartVerify` e `verify-jar.mjs` de 10 upgrades) passaram. Validação manual em jogo ([P12](UPGRADES.md#P12)) permanece pendente.


## Remote Battery — implementação (2026-12-10)

P01–P12 e [BATTERY.md](upgrades/BATTERY.md), decisões D1–D8: `remote_battery_upgrade` carrega itens de FE do portador (mãos e armadura, inventário, itens da mochila) com energia da rede vinculada e do Battery Upgrade nativo da mesma mochila, nos três targets.

- **Base comum:** `energy/EnergyTransferPlanner` (orçamento por operação a cada 10 ticks, piso de reserva, AE ↔ FE, divisão por fontes) em `common`.
- **Contrato de energia por target:** `EnergyStorageAdapter`/`Registry`/`Connection`/`Target` em `storage`, com adaptadores AE2, Refined Storage, Integrated Dynamics (canal `IngredientComponent.ENERGY`) e SCC (somente NeoForge). Tom’s Simple Storage retorna `UNSUPPORTED_ENERGY` e pausa a função.
- **Duas fontes por rede (D8, 2026-12-14):** `EnergyStorageTarget` separa a energia armazenada (`extractStored`/`insertStored`) da energia própria da rede (`stored`/`capacity`/`extract`/`insert`). `RemoteBatteryService` consulta `StoredSource` (sem piso) antes de `NetworkSource` (com piso). AE2 lê o FE do Applied Flux (`FluxKey.of(EnergyType.FE)` no `MEStorage`); RS 1.21.1/26.1.2 lê o `EnergyResource.ENERGY_RESOURCE` do Refined Types no `StorageNetworkComponent`; ID trata baterias e interfaces de energia como energia armazenada e não expõe energia de rede. As classes dos addons ficam em `AppliedFluxEnergyAccess` e `RefinedTypesEnergyAccess`, chamadas só com o mod carregado; os addons são dependências de compilação, nunca empacotadas.
- **Guard ([P10](UPGRADES.md#P10)):** `EnergyTransferGuard` com `GuardedEnergyStorage` (1.20.1/1.21.1) ou `GuardedEnergyHandler` (26.1.2) aplicados por `BackpackEnergyCapabilityMixin` à energia exposta pela mochila colocada.
- **Configuração:** arquivo de servidor `remoteBattery.networkReserveRatio` (padrão `0.2`, `0.0`–`1.0`), registrado em `RemoteBatteryConfig`.
- **Aba:** `RemoteBatteryUpgradeTab` com três alternâncias 16×16 nativas, `SourcePriorityControl`, estado do vínculo e um rótulo de estado limitado a 86 px que trunca com reticências e mostra o texto completo no tooltip, evitando o transbordo dos rótulos de Pump/XP Pump.
- **Assets ([P07](UPGRADES.md#P07)):** `design/upgrade-refresh/originals/remote_battery_upgrade.png` deriva do ícone nativo do Battery Upgrade; `export_upgrades.py` gera texturas, modelos e animações de vínculo, distribuídos entre `shared/` e os targets como os do XP Pump.
- **Verificação automatizada:** `common:test`; NeoForge 1.21.1 `check` (inclui `RemoteBatteryUpgradeTest` e `verify-jar.mjs` de 12 upgrades); Forge 1.20.1 `check` (GameTests do perfil padrão, `verifyForgeResources`, `verifyForgeProductionJar`, `verify-jar.mjs`); NeoForge 26.1.2 `check` (inclui `RemoteBatteryUpgradeTest`, 13 GameTests do perfil padrão e `verify-jar.mjs` de 13 upgrades). GameTests de energia em redes reais: `energystoredbattery` (bateria ID abaixo do piso) nos perfis Integrated dos três targets e `battery_stored_refinedstorage` (bloco de energia do Refined Types) no perfil `rs` de 26.1.2, que agora carrega o Refined Types. Applied Flux não tem GameTest (exige `glodium`). Validação manual em jogo ([P12](UPGRADES.md#P12)) permanece pendente.

## Remote Auto-Smelting — implementação (2026-12-04)

P01–P12 e [AUTO_SMELTING.md](upgrades/AUTO_SMELTING.md): `remote_auto_smelting_upgrade` existe nos três targets e estende `AutoCookingUpgradeWrapper`.

- **Ordem do tick:** `RemoteAutoSmeltingService` roda antes de `super.tick`: custódia pendente, saída, recipiente vazio e combustível. Entrada, cozimento, XP e fallbacks locais permanecem nativos (os métodos de puxada/saída nativos são privados).
- **Planejamento comum:** `cooking/RemoteCookingPlanner` define lotes (`1/8/16/32/64`, padrão `8`), preferência de carvão e a decisão de reabastecer.
- **Contexto:** reutiliza a resolução de jogador do Magnet (`RemoteMagnetService.interactingPlayer`); sem jogador ou vínculo não há acesso remoto, mas custódia conhecida ainda pode voltar à mochila.
- **Custódia:** `ItemDeliveryJournal` com etapas `smelting.*`; entrega incerta fica em quarentena e bloqueia revínculo. A XP acumulada vai a tanques locais após um escoamento remoto, espelhando o push nativo.
- **Targets:** 1.20.1 usa NBT e `ForgeHooks.getBurnTime`; 26.1.2 usa `RecipePropertySet.FURNACE_INPUT`, `FuelValues` e `LocalItemAccess`.
- **Verificação:** JUnit do planner e de regressão 1.21.1, e GameTests `auto_smelting`/`auto_smelting_backpack_first` em redes reais 26.1.2. Validação manual em jogo ([P12](UPGRADES.md#P12)) pendente.
