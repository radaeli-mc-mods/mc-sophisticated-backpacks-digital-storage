# Remote Terminal / Quick Grid — plano de implementação

> **Tema:** [Novos Upgrades Exclusivos de Storage Digital](../NOVOS.md) · **Estado:** promovido para plano oficial em [docs/upgrades/TERMINAL.md](../../upgrades/TERMINAL.md) em 2026-12-07 (implementado no NeoForge 1.21.1; a sincronização passou a seguir os terminais nativos: lista completa e diffs, busca no cliente).

## 1. Objetivo e comportamento

Adicionar `remote_terminal_upgrade` (namespace `sophisticated_backpacks_digital_storages_expansion`). Fornece uma aba de **terminal compacto universal** dentro da GUI da mochila para pesquisar, visualizar quantidades e transferir qualquer item avulso entre a rede vinculada e o jogador/mochila, sem precisar carregar um Wireless Terminal separado para cada mod de armazenamento.

Comportamento previsto:
- **Grade compacta e pesquisável dentro da aba:**
  - Campo de busca por nome, mod (`@mod`) e tag (`#tag`), ordenação (quantidade, nome) e rolagem/paginação leve.
  - Exibe ícones com contagem compacta formatada (`1.2k`, `45k`, `1.4M`) e quantidade exata no tooltip.
- **Interações diretas e familiares:**
  - **Clique esquerdo em item da grade:** extrai até 1 stack para o cursor (ou meia stack com clique direito).
  - **Shift + Clique em item da grade:** transfere até 1 stack diretamente para o inventário do jogador (ou mochila, conforme toggle de destino).
  - **Clicar na grade com item no cursor (ou Shift + Clique no inventário com a aba do Terminal aberta):** deposita o item diretamente na rede vinculada.
- **Respeito estrito à infraestrutura nativa ([P03](../../UPGRADES.md#P03)):** não substitui nem contorna o alcance sem fio nativo (exige AE2 Wireless Access Point no alcance e energia, RS Controller/Transmitter, Tom's Wireless Terminal, Integrated Dynamics Omni). Sem sinal, a grade exibe o motivo claro (ex.: *Fora de alcance*, *Sem energia*) e bloqueia transferências.

## 2. Premissas aplicáveis

[P01](../../UPGRADES.md#P01), [P02](../../UPGRADES.md#P02), [P03](../../UPGRADES.md#P03), [P04](../../UPGRADES.md#P04), [P06](../../UPGRADES.md#P06) *(exige exceção S2C paginada aprovada)*, [P07](../../UPGRADES.md#P07), [P08](../../UPGRADES.md#P08), [P10](../../UPGRADES.md#P10), [P11](../../UPGRADES.md#P11) e [P12](../../UPGRADES.md#P12).

## 3. Estado atual, APIs verificadas e contratos propostos

- **Já existente no addon:**
  - `StorageTarget` já expõe snapshot de identidades com contagens `long` (`StoredItemAmount`), inserção (`ItemInsertion`), extração (`ItemExtraction`) e permissões independentes (`INSERT`/`EXTRACT`).
  - `StorageTransferGuard` impede loops caso a própria mochila esteja exposta à rede.
  - Em `26.1.2/neoforge`, já existe o padrão aprovado de payload S2C paginado vinculado à sessão do menu (usado para o catálogo de receitas do Crafting).
- **Contratos novos propostos:**
  - Em `common`:
    - `TerminalQuery` (texto de busca, modo `@mod`/`#tag`, critério de ordenação, sentido asc/desc, índice de página, tamanho da página).
    - `TerminalViewPlanner` (filtragem, ordenação determinística, paginação e cálculo de diffs/revalidação de página sem tipos Minecraft).
    - `TerminalTransferAction` (`EXTRACT_STACK`, `EXTRACT_HALF`, `EXTRACT_ONE`, `SHIFT_EXTRACT`, `INSERT_CURSOR`, `INSERT_ONE_CURSOR`, `SHIFT_INSERT_SLOT`).
  - Por target:
    - `RemoteTerminalService` (conecta via `StorageAdapterRegistry`, monta snapshot sob demanda, aplica `TerminalViewPlanner`, executa extração/inserção com `StorageTransferGuard` e recuperação [P08](../../UPGRADES.md#P08)).
    - Payload S2C efêmero `TerminalPageSyncPayload` (envia apenas os `N` itens visíveis da janela atual — ex.: 24 ou 36 entradas — + total de resultados + estado da conexão + número de revisão).
    - Payload/ação C2S (via canal do container Sophisticated ou par C2S/S2C dedicado com validação estrita de `containerId`, aba aberta e wrapper instalado — ver [P04](../../UPGRADES.md#P04)).

## 4. Arquitetura e implementação

- **Item e receita ([P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07)):**
  - `RemoteTerminalUpgradeItem` estendendo `LinkedStorageUpgradeItem`, limite de 1 por mochila.
  - Receita padrão [P07](../../UPGRADES.md#P07) com ingrediente central a definir (ver decisões em aberto).
- **Sincronização eficiente e segura ([P11](../../UPGRADES.md#P11)):**
  - **Sob demanda, nunca em background:** nenhum dado de rede é sincronizado quando a aba do Terminal está fechada.
  - **Atualização controlada:** ao abrir a aba, mudar busca/ordenação/página, ou após uma transferência, o servidor envia imediatamente a nova página; enquanto aberta sem interação, atualiza apenas em intervalo leve (ex.: a cada 20 ticks) e somente se o hash/resumo da página tiver mudado.
  - **Identidade exata nas ações:** cada item clicado referencia sua identidade real validada no servidor (com componentes/NBT completos), nunca um índice cego sujeito a desincronização se a rede mudou entre frames.
- **Compatibilidade multiloader:**
  - `common`: `TerminalQuery`, `TerminalViewPlanner`, formatação compacta de quantidades (`1.2k`, `3.4M`).
  - `1.20.1/forge`: `SimpleChannel` (ou canal Sophisticated para C2S + `SimpleChannel` S2C mínimo), renderização via `GuiGraphics`.
  - `1.21.1/neoforge`: `CustomPacketPayload` S2C paginado, `GuiGraphics` + `DataComponent` para busca/ordenação persistidas opcionalmente.
  - `26.1.2/neoforge`: `CustomPacketPayload` S2C seguindo a mesma política do catálogo do Crafting, `GuiGraphicsExtractor` e transações locais via `LocalItemAccess` ao mover para mochila/inventário.

## 5. Matriz de compatibilidade por backend

| Backend | Suporte | Observações |
| --- | --- | --- |
| AE2 | Sim | Requer `EXTRACT` para retirar e `INSERT` para depositar; se o jogador tiver só leitura/inserção, desabilita a operação não autorizada com feedback claro. |
| Refined Storage | Sim | Usa `StorageNetworkComponent` e permissões `INSERT`/`EXTRACT` independentes. |
| Tom's Simple Storage | Sim | Usa `NetworkInventory` + tracker já inicializado; como não há simulação pública de inserção, devolve sobra ao cursor/inventário se a rede encher. |
| Integrated Dynamics + Tunnels | Sim | Usa `IngredientCollectionPrototypeMap` via `IngredientChannelPositioned` + `IntegratedPositionScope`. |
| SCC (NeoForge) | Sim | Lista itens via `SccStorageAdapter` respeitando permissões e limites nativos. |

## 6. Fluxo operacional, falhas e ciclo de vida

1. Jogador abre a aba `RemoteTerminalUpgradeTab` → cliente solicita página inicial ao servidor (enviando busca/ordenação/página).
2. Servidor valida menu, aba aberta, wrapper instalado e habilitado ([P04](../../UPGRADES.md#P04)), abre `StorageTransferGuard`, consulta a rede e responde com a página compacta + status de conexão.
3. Ao clicar para extrair/inserir:
   - Limite de taxa server-side (evita flood de pacotes).
   - Extração usa quantidade real retornada pelo adaptador ([P08](../../UPGRADES.md#P08)), nunca a contagem exibida no cliente; qualquer sobra que não couber no cursor/inventário/mochila tenta retorno imediato à rede (se tiver permissão `INSERT`) ou cai na recuperação segura do jogador.
   - Inserção do cursor/inventário só consome exatamente o aceito pela rede e preserva o restante no cursor/slot original.
4. Ao fechar a aba ou remover o upgrade, o servidor descarta qualquer estado transitório da sessão (zero cache duradouro no wrapper — [P11](../../UPGRADES.md#P11)).

## 7. Etapas de entrega e gates de validação

- [ ] Aprovar exceção S2C paginada em [UPGRADES.md](../../UPGRADES.md#P06) para a página transitória do Terminal.
- [ ] Implementar `TerminalQuery`, `TerminalViewPlanner`, formatação de quantidades e suíte unitária em `common`.
- [ ] Implementar `RemoteTerminalService`, protocolo S2C paginado e container/aba nos três targets.
- [ ] Criar ícone 16×16 original compatível com [UPGRADE_VISUALS.md](../../design/UPGRADE_VISUALS.md) e gerar variantes/animações.
- [ ] Regressões automatizadas: busca por nome/`@mod`/`#tag`, paginação estável, clique/meia-stack/Shift+clique, permissão só-inserção/só-extração, rede cheia devolvendo sobra ao cursor, proteção contra ciclo com mochila exposta à rede e pacotes forjados/aba fechada ignorados.
- [ ] **Validação manual em jogo ([P12](../../UPGRADES.md#P12)):** testar com redes grandes (centenas de tipos de itens), scroll/busca em 1080p e escalas de GUI diferentes, e latência em servidor dedicado nos cinco backends.

## 8. Decisões em aberto

1. **Escopo de acesso sem fio:** o Terminal deve obedecer 100% à [P03](../../UPGRADES.md#P03) (funcionar apenas dentro do alcance wireless nativo de cada backend — o que evita competir de forma desleal com upgrades dimensionais do AE2/RS)?
2. **Tamanho da grade na aba:** prefere uma grade bem compacta dentro da aba lateral padrão do Sophisticated (ex.: 4×4 ou 5×4 slots + barra de busca + paginação) para manter a identidade visual de aba do Sophisticated, ou uma aba expandida mais larga (como a do Crafting)?
3. **Shift+Clique no inventário do jogador com a aba aberta:** quando o jogador dá Shift+Clique em um item do próprio inventário com a aba do Terminal aberta, deve enviar para a rede vinculada (como um terminal real) ou manter o Shift+Clique padrão da mochila (enviar para a mochila) e usar clique direto na grade do Terminal para depositar?
4. **Sincronização de busca com JEI/EMI:** incluir toggle opcional para sincronizar a barra de busca do Terminal com a barra de busca do JEI/EMI (como fazem terminais do AE2/RS)?
