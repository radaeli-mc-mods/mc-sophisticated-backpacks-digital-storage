# Restock — plano de implementação

## 1. Objetivo e comportamento

Adicionar `remote_restock_upgrade`. O botão **Abastecer** busca itens filtrados na rede vinculada e preenche a mochila até sua capacidade. Não modifica diretamente inventário do jogador e não define metas por item. Não oferece prioridade nem transferência por clique em containers externos.

Usar filtros avançados de permissão, bloqueio e conteúdo da mochila. O modo por conteúdo considera identidades presentes no início do pedido; não expande a seleção com itens recém-inseridos.

## 2. Premissas aplicáveis

[P02 — vínculo](../UPGRADES.md#P02), [P04 — GUI](../UPGRADES.md#P04), [P06 — instalação](../UPGRADES.md#P06), [P08 — recuperação](../UPGRADES.md#P08), [P10 — guard de saída](../UPGRADES.md#P10) e [P11 — desempenho](../UPGRADES.md#P11). Aplicar [P03](../UPGRADES.md#P03) e [P07](../UPGRADES.md#P07).

## 3. Estado atual e dependências

**Implementação atual (2026-10-12):** serviço de extração, limites de capacidade, recuperação, prioridade fixa rede→mochila, aba manual e receita foram registrados. A UI/serviço reaproveitam `DepositFilterLogic` em modo `INVENTORY` para snapshot do conteúdo, em vez de `ContentsFilterLogic` da especificação inicial. Sua textura 16×16 parte do ícone avançado original, incluindo o padrão de cantos e pontos de borda, e usa a paleta remota do Magnet; o modelo aponta para o asset local. Build e início do cliente passaram; aparência em jogo, filtros e transferências continuam sem prova manual.

**Linha visual (2026-10-31, P07):** a textura segue a [linha visual dos upgrades remotos](../design/UPGRADE_VISUALS.md): ícone original preservado, um canto por rede, sprite da rede vinculada e animações de vínculo e de troca de rede. Vale para NeoForge 1.21.1 e 26.1.2, e Forge 1.20.1. No target 26.1.2, quadros avaliados durante a extração da hotbar são enviados ao atlas em `RenderFrameEvent.Pre`, antes do desenho; a compilação não encerra a validação visual em jogo de P12.

**Verificado:** Restock nativo usa `ContentsFilterLogic`; seu wrapper expõe `restockFromHandler(IItemHandler)` e `onHandlerInteract`. Essas APIs recebem inventário real, não um snapshot de rede. A base atual só insere na rede e o snapshot existente guarda identidades, não quantidades.

**Proposto:** consulta com contagens, `ItemExtraction`, autorização de extração, motor de rede → inventário e guard externo de saída. Restock é a primeira função consumidora desses contratos, definidos no [plano principal](../UPGRADES.md).

## 4. Implementação

- Item/wrapper: usar base universal, limite/conflitos Restock e `ContentsFilterLogic` com configuração avançada nativa.
- Container/aba: botão Abastecer, controles nativos, vínculo e feedback de quantidade realmente recebida.
- Serviço: consultar candidatos filtrados em ordem estável de identidade, planejar capacidade por candidato e processar uma oferta de cada vez.
- Destino: usar o caminho nativo de inserção da mochila, respeitando limites, memória e filtros; não escrever diretamente em slots.
- Adaptadores: AE2/RS simulam extração nativa; Tom’s estima pela consulta e executa `pullStack`. Normalizar resultados reais e preservar componentes.
- Persistência: somente vínculo/configuração; recuperação normal é síncrona. Não representar `SnapshotItemHandler` como fonte gravável.

## 5. Fluxo operacional

1. Validar ação pela GUI e conectar com consulta/extração.
2. Abrir guard de saída da própria mochila antes de consultar recursos usados pela transferência.
3. Capturar referências de conteúdo inicial e lista de candidatos; ignorar quantidade não positiva.
4. Calcular espaço aceito pelo destino e pedir somente essa quantidade à rede.
5. Inserir o stack realmente extraído, sem presumir o valor simulado.
6. Devolver excedente conforme recuperação compartilhada; se necessário, usar inserção na rede com autorização independente.
7. Contabilizar recebimento real, liberar guard e atualizar feedback.

## 6. Falhas e ciclo de vida

Mochila cheia não extrai. Mudança de disponibilidade pode produzir extração menor ou vazia. Negação de inserção na rede não deve impedir Restock se a extração for permitida; a recuperação usa caminhos locais quando não puder devolver à rede.

Guard impede que o conteúdo da mochila seja retirado pela própria rede e anunciado como abastecimento. Um handler que já tenha agregado caches deve continuar respeitando o bloqueio no commit. Não iniciar outra oferta após uma falha cuja quantidade comprometida seja desconhecida.

## 7. Etapas de entrega

- [ ] Implementar contratos de extração/consulta e permissões; gate: os três adaptadores retornam quantidades reais corretas.
- [ ] Implementar guard de saída e recuperação; gate: própria mochila exposta à rede não gera movimento fictício.
- [ ] Registrar item, filtros e GUI; gate: botão funciona imediatamente após instalar.
- [ ] Completar regressão; gate: capacidade, componentes e dados persistidos aprovados.

## 8. Validação e aceitação

Testes: modos de filtro, conteúdo inicial, memória, stacks não empilháveis, componentes, destino cheio, simulação superestimada, extração parcial, mudança do destino e fallback de recuperação.

Em jogo: rede → mochila nos três sistemas, permissão de extração sem inserção, instalação/remoção na GUI, mochila colocada, rede compartilhando a própria mochila e reinício. **Aceito quando** somente itens elegíveis entram, a extração é limitada à capacidade e nenhuma sobra é descartada.

[Critérios comuns](../UPGRADES.md#P12) · [Voltar ao catálogo](../UPGRADES.md)

## SCC integration

The NeoForge path includes SCC 1.5.3 through the shared adapters. Follow the function-specific phase and acceptance criteria in [SCC integration](../integrations/SCC.md), together with P02–P12. Implementation is present; network/GUI/runtime acceptance remains pending. Pump remote support is limited to fluids without added components.

## Stored content — correção de 2026-10-30

P03/P05/P06/P08/P10/P11: Pickup e Magnet avaliam conteúdo separadamente por destino: a rede usa identidades presentes no backend; a mochila conserva o filtro nativo, incluindo memória. Prioridade oferece somente a sobra ao destino seguinte, que precisa aprovar seu próprio filtro. A consulta de presença em StorageTarget não exige extração nem usa simulação de extração; comparações reutilizam stackMatchesFilter e só restringem por tipo no modo ITEM. As consultas são transitórias, sem cache entre operações.

Restock inicializa INVENTORY apenas quando não há configuração salva; reconstrução não sobrescreve ALLOW/BLOCK. Containers de Pickup/Magnet consultam o wrapper atual após sincronização. Deposit continua comparando com conteúdo da rede; Restock usa o snapshot inicial da mochila. No Forge, a consulta do Deposit passa a ocorrer dentro do guard.

A ausência de transferência manual relatada em Tom’s/SCC ainda exige reprodução com rede real. Testes isolados de filtro não comprovam descoberta da topologia, sincronização da GUI ou permissões em mundo. Validar os três modos, reabertura/reinstalação/reinício, conteúdo somente em cada destino, memória, componentes, ambas as prioridades e redes cheias/offline. Gates de jogo de P12 permanecem abertos; publicação no portal continua adiada conforme o plano SCC.

## Target NeoForge 26.1.2

O porte desta função preserva seu comportamento e as premissas P01–P12 aplicáveis. A implementação específica e os testes ficam no target 26.1.2; versões antigas conservam suas próprias fontes. APIs fixadas, transferência transacional, matriz por backend e evidências são registradas no [plano de porte](../PORT_26_1_2.md). Implementação, testes automatizados e aceitação manual são estados distintos.

O target usa inventário Sophisticated transacional, snapshot de identidades e extração real, preservando a recuperação e os filtros (P03/P05/P08/P10). O GameTest aciona o container nativo e verifica a conservação após extração da rede. A evidência automatizada não encerra a aceitação manual P12.

Correção da hotbar no NeoForge 26.1.2 (P07/P12): atualizar o atlas de texturas não invalida a imagem pronta mantida por GuiItemAtlas. LinkedUpgradeGuiAnimationMixin marca ItemStackRenderState como animado somente durante a transição e somente para LinkedModelProperty. Isso faz o cache da GUI redesenhar o canvas a cada frame; ao terminar, o ícone estático volta a ser reutilizado. A correção anterior de upload, isoladamente, não resolveu a hotbar, conforme reprodução do usuário. Validação visual desta correção permanece pendente.

## Integrated Dynamics — fundação e porte Forge

P01–P04/P07–P12: a [fase 1 da integração](../integrations/INTEGRATED_DYNAMICS_PHASE_1.md) acrescenta vínculo universal por Omni e revalidação de acesso no piloto. O formato persistido e as reservas existentes permanecem preservados. A [fase 2](../integrations/INTEGRATED_DYNAMICS_PHASE_2.md) implementa os contratos básicos de itens/fluidos e o quinto estado visual do piloto. A [fase 10](../integrations/INTEGRATED_DYNAMICS_PHASE_10.md) porta esses contratos para Forge 1.20.1; `:forge:compileJava` passou. O aceite geral em jogo dos três loaders foi comunicado pelo usuário em 2026-11-25. As evidências automatizadas das correções e seus limites estão no [relatório](../relatorio-integrated-dynamics.md); listas antigas não representam aceite individual de cada cenário.

## Integrated Dynamics — porte 26.1.2

P01–P12: o [port 26.1.2](../integrations/INTEGRATED_DYNAMICS_26_1_2.md) acrescenta o backend transacional aos serviços existentes desta função. Preserva Omni, filtros, prioridade aplicável, reservas e recuperação. Os GameTests nativos desta função fazem parte dos perfis integrated/terminals/full/all; comandos, evidências e limites ficam no registro. Na rodada original do port, o usuário dispensou testes de interação com Java; o aceite geral comunicado posteriormente está registrado acima.

## Continuação de abastecimento — F04, 2026-11-25

P03/P08/P10/P11: um clique continua cada identidade enquanto houver estoque e capacidade. Cada oferta respeita o máximo nativo da stack, revalida instalação/acesso e calcula novamente o espaço. O pedido é síncrono, com orçamento global de 1.024 lotes; ao esgotá-lo, informa que outro clique continua. Não há tarefa persistida entre ticks. Identidades elegíveis permanecem congeladas antes da primeira inserção e sobras usam custódia/checkpoints, sem reenviar resultados incertos.

Verificação F04: as regressões passaram nos três targets (JUnit nos NeoForge e driver GameTest Forge). Cobrem 256 pedras em um pedido, estoque parcial, itens não empilháveis, slots ampliados, extrações nativas parciais e esgotamento do orçamento. Os 16 GameTests Forge continuaram verdes.

## Target NeoForge 26.3

P01–P12: o [porte 26.3](../PORT_26_3.md) preserva o comportamento desta função com AE2, Tom's e Integrated Dynamics; Refined Storage e SCC não têm versão 26.3. Evidências e limites no registro do porte.
