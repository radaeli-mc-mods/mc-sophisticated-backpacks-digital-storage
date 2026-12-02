# Remote Loadout / Kit Switcher — plano de implementação

> **Tema:** [Novos Upgrades Exclusivos de Storage Digital](../NOVOS.md) · **Estado:** proposto (não implementado)

## 1. Objetivo e comportamento

Adicionar `remote_loadout_upgrade` (namespace `sophisticated_backpacks_digital_storages_expansion`). Permite salvar de **2 a 4 perfis (kits)** de equipamentos — por exemplo *Mineração*, *Construção*, *Combate* e *Automação* — e trocar em um clique a hotbar, a mão secundária e/ou a armadura do jogador contra a rede digital vinculada (com fallback opcional na mochila).

Comportamento previsto:
- **Definição de perfis (fantasma/template):**
  - Cada perfil guarda o template dos slots cobertos (por padrão: 9 slots da hotbar + offhand + 4 slots de armadura = 14 posições, com opção de incluir/ignorar armadura por perfil) e um nome/ícone curto configurável.
  - Botão **Capturar atual** grava o layout atual do jogador como filtros fantasma do perfil selecionado (sem mover nenhum item), permitindo ajustar match de componentes/durabilidade/encantamentos (ex.: distinguir picareta *Silk Touch* de picareta *Fortune*!).
- **Troca segura em 1 clique (**Aplicar kit**):**
  1. Compara o que já está no slot do jogador com o template do perfil (itens que já satisfazem o slot ficam intocados, evitando movimentação desnecessária).
  2. Verifica se a rede (ou mochila, pela prioridade [P05](../../UPGRADES.md#P05)) tem capacidade/permissão para guardar os itens atuais que sairão dos slots e se possui os itens do kit desejado.
  3. **Execução segura com custódia ([P08](../../UPGRADES.md#P08)/[P09](../../UPGRADES.md#P09)):** guarda os itens antigos na rede/mochila e puxa os itens do kit novo; se algum item do kit estiver ausente na rede, o slot permanece vazio (ou mantém o item antigo, conforme configuração) e a aba informa claramente o que faltou — **nunca perde nem sobrescreve um item do jogador**.
- **Proteção da própria mochila:** nunca tenta guardar a mochila atualmente equipada/aberta que contém o upgrade!
- **Contexto ([P04](../../UPGRADES.md#P04)):** somente portador (`ServerPlayer` válido) pela GUI aberta no servidor.

## 2. Premissas aplicáveis

[P01](../../UPGRADES.md#P01), [P02](../../UPGRADES.md#P02), [P03](../../UPGRADES.md#P03), [P04](../../UPGRADES.md#P04), [P05](../../UPGRADES.md#P05), [P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07), [P08](../../UPGRADES.md#P08), [P09](../../UPGRADES.md#P09), [P10](../../UPGRADES.md#P10), [P11](../../UPGRADES.md#P11) e [P12](../../UPGRADES.md#P12).

## 3. Estado atual, APIs verificadas e contratos propostos

- **Já existente no addon:**
  - `StorageTarget` com `INSERT`/`EXTRACT` independentes, `UpgradeItemSources`, `LazySourceList`, `StorageTransferGuard`, `CheckpointedDelivery` e `DeliveryJournal` (custódia com `IN_FLIGHT`/quarentena e preservação de stacks ampliadas e componentes).
  - `PriorityLinkedStorageUpgradeWrapper` e `UpgradeOperationContext`.
- **Contratos novos propostos:**
  - Em `common`:
    - `LoadoutProfile` (índice do perfil, nome curto, flags `includeArmor`/`includeOffhand`/`matchComponents`, mapa `slotIndex -> LoadoutSlotFilter`).
    - `LoadoutDiffPlanner` (calcula o plano mínimo de operações: `KEEP`, `MOVE_INTERNAL_SLOT` se o item já está em outro slot da hotbar/armadura, `STORE_OLD`, `FETCH_NEW`, evitando enviar e re-puxar o mesmo item).
  - Por target:
    - `RemoteLoadoutService` (execução slot a slot com planejamento prévio, exclusão explícita da própria mochila pelo UUID de conteúdo, custódia por item em trânsito e relatório conciso: *Trocados X itens · Y indisponíveis*).

## 4. Arquitetura e implementação

- **Item e receita ([P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07)):**
  - `RemoteLoadoutUpgradeItem` estendendo `LinkedStorageUpgradeItem`, limite de 1 por mochila.
  - Receita padrão [P07](../../UPGRADES.md#P07) com ingrediente central a definir (ex.: `sophisticatedbackpacks:advanced_refill_upgrade` ou `minecraft:armor_stand` — ver decisões em aberto).
- **Persistência enxuta ([P11](../../UPGRADES.md#P11)):**
  - Persistir nos dados do item do upgrade apenas os templates leves (identidade + componentes relevantes de filtro, nunca `ItemStack` real de estoque) + `DeliveryJournal` apenas quando houver item em trânsito/quarentena.
- **UI na aba (`RemoteLoadoutUpgradeTab`):**
  - Seletor de perfil (abas/botões `1 | 2 | 3 | 4`), mini-visualização dos slots do kit (9 hotbar + offhand + 4 armadura clicáveis como slots fantasma para ajuste fino), botões **Capturar atual** e **Aplicar kit**, toggle de incluir armadura, toggle de prioridade (**Rede primeiro / Mochila primeiro**) e resumo de vínculo.
- **Compatibilidade multiloader:**
  - `common`: `LoadoutProfile`, `LoadoutDiffPlanner` e validação de limites de perfis.
  - `1.20.1/forge`: serialização em NBT compacto no item do upgrade; slots de armadura via `Inventory.armor` / `offhand`.
  - `1.21.1/neoforge`: `DataComponent` com `Codec`/`StreamCodec`.
  - `26.1.2/neoforge`: verificar mudanças nos slots de equipamento (`EquipmentSlot` / `Inventory`) e usar `LocalItemAccess` para o fallback da mochila antes das operações remotas imediatas.

## 5. Matriz de compatibilidade por backend

| Backend | Suporte | Observações |
| --- | --- | --- |
| AE2 | Sim | Preserva integralmente encantamentos, trims, danos e componentes via `AEItemKey`; exige `INSERT` + `EXTRACT`. |
| Refined Storage | Sim | Preserva componentes via `ItemResource`; valida `INSERT` e `EXTRACT` separadamente. |
| Tom's Simple Storage | Sim | Como não há simulação de inserção, checa capacidade local de fallback antes de desmontar o kit atual. |
| Integrated Dynamics + Tunnels | Sim | Usa `IngredientChannelPositioned` + `IntegratedPositionScope`. |
| SCC (NeoForge) | Parcial / com proteção | Conferir limitação de componentes do SCC ([SCC.md](../../integrations/SCC.md)): itens com componentes incompatíveis com SCC não são enviados à rede SCC e usam fallback na mochila ou permanecem no jogador. |

## 6. Fluxo operacional, falhas e ciclo de vida

1. Validar menu/aba/wrapper/portador ([P04](../../UPGRADES.md#P04)), ausência de custódia pendente ([P09](../../UPGRADES.md#P09)) e limite de 1 troca por tick.
2. Abrir `StorageTransferGuard` (entrada + saída — [P10](../../UPGRADES.md#P10)).
3. Rodar `LoadoutDiffPlanner`:
   - Ignorar qualquer slot que contenha a própria mochila em uso.
   - Reaproveitar itens já presentes em outros slots cobertos pelo kit (troca interna de posição sem tocar na rede).
4. Para cada slot alterado:
   - **Etapa de guarda:** tentar armazenar o item antigo no destino primário (Rede primeiro) e fallback (Mochila); se nenhum aceitar, **pular esse slot** (mantém o item antigo seguro no jogador e não sobrescreve).
   - **Etapa de retirada:** apenas para slots liberados (ou que já estavam vazios), extrair o item correspondente ao filtro do kit (respeitando `matchComponents` / ignorando durabilidade se configurado para ferramentas gastas!) e colocar no slot do jogador.
5. Qualquer exceção incerta aciona `DeliveryJournal` (`IN_FLIGHT`/quarentena) e interrompe imediatamente os slots restantes, preservando integridade total ([P08](../../UPGRADES.md#P08)/[P09](../../UPGRADES.md#P09)).

## 7. Etapas de entrega e gates de validação

- [ ] Implementar `LoadoutProfile`, `LoadoutDiffPlanner` e testes unitários em `common` (reordenação interna, itens já corretos, slots vazios, exclusão da mochila).
- [ ] Implementar `RemoteLoadoutService`, serialização, container e aba nos três targets.
- [ ] Criar ícone 16×16 original compatível com [UPGRADE_VISUALS.md](../../design/UPGRADE_VISUALS.md) e gerar variantes/animações.
- [ ] Regressões automatizadas: troca completa de hotbar + armadura, ferramenta gasta casando com filtro ignorando durabilidade, distinção Fortune vs. Silk Touch, rede cheia mantendo item no jogador, proteção da própria mochila e quarentena em falha parcial.
- [ ] **Validação manual em jogo ([P12](../../UPGRADES.md#P12)):** testar alternância entre 3 kits em single player e servidor dedicado nos cinco backends (incluindo verificação de armaduras com trims/encantamentos e mochila equipada no peitoral vs. Curios).

## 8. Decisões em aberto

1. **Durabilidade no matching de ferramentas/armaduras:** ao capturar um kit com uma picareta gasta ou nova, o padrão deve ser **comparar encantamentos/componentes mas ignorar dano/durabilidade** (para que a mesma picareta continue casando depois de usada)?
2. **Mochila equipada no peitoral (sem Curios):** quando a mochila está no slot de peitoral, o perfil deve automaticamente bloquear/pular o slot de peitoral (protegendo a mochila), mantendo troca normal nos demais slots de armadura (capacete, calça, botas)?
3. **Quantidade de perfis:** 3 ou 4 perfis por upgrade é o ponto ideal de ergonomia na aba?
4. **Atalho de teclado:** faz sentido permitir trocar de perfil via keybind (ligado ao plano [KEYBINDS.md](../qol/KEYBINDS.md)) ou manter a troca inicialmente apenas pela aba da mochila?
