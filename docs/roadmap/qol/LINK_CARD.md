# Network Link Card (Vínculo em Lote) — plano de implementação

> **Tema:** [Qualidade de Vida (QoL) & Fluxo](../QOL.md) · **Estado:** proposto (não implementado)

## 1. Objetivo e comportamento

Adicionar o item utilitário `network_link_card` (namespace `sophisticated_backpacks_digital_storages_expansion`) para copiar e aplicar um endpoint de rede digital em lote a múltiplos upgrades remotos, eliminando o atrito de retirar, vincular um por um e recolocar vários upgrades ao montar uma mochila, mudar de base ou migrar entre redes (ex.: Tom’s → AE2).

Comportamento previsto:
- **Gravar endpoint no cartão:** Shift + Clique Direito com o `network_link_card` em qualquer endpoint válido (AE2 Wireless Access Point, RS Controller, Tom’s Terminal, Integrated Dynamics Omni, SCC) grava o endpoint usando exatamente o mesmo `EndpointLinkHandler` e as mesmas regras de autorização ([P02](../../UPGRADES.md#P02), [P03](../../UPGRADES.md#P03)).
- **Aplicar em lote em mochila colocada (ou segurada):**
  - **Mochila colocada:** Shift + Clique Direito com o cartão vinculado em uma mochila colocada do Sophisticated aplica o vínculo a todos os upgrades `ManuallyLinkedUpgrade` instalados na mochila.
  - **Na grade de criação (2×2 ou 3×3):** combinar `network_link_card` (vinculado) + 1 `ManuallyLinkedUpgrade` copia o vínculo para o upgrade e **devolve o cartão preservado** (`getCraftingRemainingItem` / `remainingItems`), facilitando vincular upgrades soltos no inventário!
  - **Desvincular o cartão:** mesma regra de [P02](../../UPGRADES.md#P02) — colocar somente o `network_link_card` vinculado na grade de crafting limpa seu vínculo.
- **Proteção total de reservas ([P09](../../UPGRADES.md#P09)):** ao aplicar em lote numa mochila, consulta `canChangeBinding(upgradeStack)` em cada upgrade. Upgrades com reserva/quarentena pendente são **pulados com segurança** e o resumo informa explicitamente: *"Vinculados X upgrades · Y pulados por reserva pendente"*.
- **Vínculo continua individual em cada upgrade ([P02](../../UPGRADES.md#P02)):** o cartão é apenas um copiador manual; não cria vínculo dinâmico nem failover automático entre upgrades.

## 2. Premissas aplicáveis

[P01](../../UPGRADES.md#P01), [P02](../../UPGRADES.md#P02), [P03](../../UPGRADES.md#P03), [P04](../../UPGRADES.md#P04), [P07](../../UPGRADES.md#P07), [P09](../../UPGRADES.md#P09), [P11](../../UPGRADES.md#P11) e [P12](../../UPGRADES.md#P12).

## 3. Estado atual, APIs verificadas e contratos propostos

- **Já existente no addon:**
  - `ManuallyLinkedUpgrade` (interface compartilhada por todos os upgrades vinculados), `EndpointLinkHandler`, `EndpointBinding`, `UnlinkUpgradeRecipe`, `StorageText.tooltipSummary` e animação de vínculo (`linked_at` / `linked_from`).
  - `BackpackBlockEntity` / `BackpackWrapper` do Sophisticated Backpacks expõem `getUpgradeHandler()` para leitura e atualização segura dos upgrades instalados.
- **Contratos novos propostos:**
  - Em `common`: `BatchLinkReport` (contagens: `linkedCount`, `unchangedCount`, `skippedPendingReservationCount`, `incompatibleCapabilityWarningCount`).
  - Por target:
    - `NetworkLinkCardItem` implementando `ManuallyLinkedUpgrade` (com `canChangeBinding` sempre `true` pois o cartão nunca guarda reservas).
    - `BatchLinkService` (revalida permissão do jogador no endpoint salvo antes de aplicar em lote? Ver decisões em aberto; atualiza cada upgrade compatível disparando `linked_at` / `linked_from` para preservar a animação visual!).
    - `CopyLinkRecipe` (receita shapeless customizada: 1 `NetworkLinkCardItem` vinculado + 1 `ManuallyLinkedUpgrade` sem reserva pendente → cópia do upgrade com o vínculo do cartão; cartão permanece na grade).

## 4. Arquitetura e implementação

- **Item, receita e visual ([P07](../../UPGRADES.md#P07)):**
  - Receita simples e barata (ex.: papel/placa de ferro + pó de redstone + pérola do Ender) para estar acessível logo no início do uso do addon.
  - Visual seguindo a paleta da [linha visual dos upgrades remotos](../../design/UPGRADE_VISUALS.md): tela verde quando sem vínculo, tela escura e detalhe na cor da rede vinculada (AE2, RS, Tom's, SCC, Integrated) + tooltip hierárquica idêntica a [P02](../../UPGRADES.md#P02).
  - Não entra na tag `sophisticatedbackpacks:upgrade` (é ferramenta, não upgrade instalável).
- **Aplicação na mochila:**
  - Interceptar `useOn` no `NetworkLinkCardItem`:
    1. Primeiro tentar vincular a um endpoint de rede via `EndpointLinkHandler` (se o bloco clicado for um endpoint de AE2/RS/Tom's/ID/SCC).
    2. Caso contrário, se o bloco clicado for uma mochila Sophisticated colocada (e o jogador puder interagir com ela — proteção de mundo/claims), invocar `BatchLinkService.applyToBackpack(...)`.
  - Também suportar ação opcional com a mochila equipada (ver decisões em aberto).
- **Compatibilidade multiloader:**
  - `common`: `BatchLinkReport`.
  - `1.20.1/forge`: `CustomRecipe` com `getRemainingItems` preservando o cartão; persistência NBT idêntica a `EndpointBinding`.
  - `1.21.1/neoforge` e `26.1.2/neoforge`: `CustomRecipe` com `DataComponent` idêntico a `EndpointBinding` e `getRemainingItems` preservando o cartão.

## 5. Matriz de compatibilidade por backend

| Backend | Suporte | Observações |
| --- | --- | --- |
| AE2 | Sim | Grava Access Point no cartão e replica para todos os upgrades. |
| Refined Storage | Sim | Grava Controller no cartão e replica. |
| Tom's Simple Storage | Sim | Grava Terminal no cartão; se houver `Remote Pump` ou `Remote XP Pump` na mochila, vincula e sinaliza no resumo que há upgrade incompatível com fluidos ([P02](../../UPGRADES.md#P02)). |
| Integrated Dynamics + Tunnels | Sim | Grava posição/face do Omni no cartão e replica. |
| SCC (NeoForge) | Sim | Grava endpoint SCC e replica. |

## 6. Fluxo operacional, falhas e ciclo de vida

1. Jogador vincula o cartão no endpoint (Shift + Clique Direito) → cartão grava `EndpointBinding` e toca animação/som curto.
2. Jogador dá Shift + Clique Direito na mochila colocada → servidor valida jogador real, interação permitida com o bloco da mochila e percorre os slots de upgrade:
   - Ignora upgrades não-`ManuallyLinkedUpgrade`.
   - Pula upgrades cujo `canChangeBinding` retorne `false` (reserva/quarentena P09).
   - Atualiza `EndpointBinding` nos demais (preservando filtros, prioridades e componentes) e salva o `UpgradeHandler` da mochila.
3. Retorna mensagem curta na action bar resumindo quantos upgrades foram vinculados, mantidos ou pulados.
4. Na grade de crafting (`CopyLinkRecipe`), recusa se o cartão estiver sem vínculo ou se o upgrade alvo tiver reserva pendente (`!canChangeBinding`).

## 7. Etapas de entrega e gates de validação

- [ ] Implementar `BatchLinkReport` e testes em `common`.
- [ ] Implementar `NetworkLinkCardItem`, `BatchLinkService`, `CopyLinkRecipe` e integração com `UnlinkUpgradeRecipe` nos três targets.
- [ ] Criar sprite 16×16 do cartão com variantes visuais por rede e traduções EN-US/PT-BR.
- [ ] Regressões automatizadas: vínculo em lote em mochila com múltiplos upgrades, preservação de filtros/prioridades, pulo de upgrade em reserva/quarentena, receita de cópia preservando o cartão, desvínculo do cartão e isolamento sem backends opcionais.
- [ ] **Validação manual em jogo ([P12](../../UPGRADES.md#P12)):** migrar uma mochila com 5+ upgrades de Tom's para AE2 e de AE2 para RS/ID em single player e servidor dedicado.

## 8. Decisões em aberto

1. **Aplicar na mochila equipada sem precisar colocá-la no chão:** vale permitir **Shift + Clique Direito no ar** com o cartão na mão para aplicar o vínculo diretamente na mochila equipada (peitoral/Curios), além da mochila colocada no chão?
2. **Revalidação ao copiar vínculo:** ao aplicar o cartão numa mochila longe da base (em outra dimensão/chunk descarregado), o cartão deve apenas copiar o `EndpointBinding` salvo (já que cada operação dos upgrades revalida a rede em runtime conforme [P03](../../UPGRADES.md#P03)), sem exigir que o chunk do endpoint esteja carregado no momento da cópia?
3. **Limpeza em lote:** faz sentido um modo ou ação secundária no cartão sem vínculo (ou receita separada) para desvincular todos os upgrades de uma mochila, ou manter o desvínculo individual na grade conforme [P02](../../UPGRADES.md#P02)?
