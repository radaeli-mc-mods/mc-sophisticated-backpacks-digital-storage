# Modo Automático e Cotas no Deposit / Restock — plano de implementação

> **Tema:** [Qualidade de Vida (QoL) & Fluxo](../QOL.md) · **Estado:** proposto (não implementado)

## 1. Objetivo e comportamento

Evoluir os upgrades já existentes `remote_deposit_upgrade` ([DEPOSIT.md](../../upgrades/DEPOSIT.md)) e `remote_restock_upgrade` ([RESTOCK.md](../../upgrades/RESTOCK.md)) — sem criar itens duplicados e preservando 100% dos mundos e configurações existentes ([P11](../../UPGRADES.md#P11)) — adicionando duas capacidades muito pedidas:

1. **Modo de disparo configurável (`TriggerMode`):**
   - `MANUAL` *(padrão — preserva comportamento atual)*: executa apenas ao clicar no botão da aba (ou via keybind de [KEYBINDS.md](KEYBINDS.md)).
   - `ON_CLOSE`: executa automaticamente uma vez quando o jogador fecha a GUI da mochila (excelente para quem organiza loot manualmente e quer esvaziar/reabastecer ao fechar, sem rodar no tick!).
   - `AUTO_PERIODIC`: executa automaticamente em intervalo seguro de cooldown (ex.: a cada 60–100 ticks) enquanto a mochila tem um `ServerPlayer` válido no contexto ([P04](../../UPGRADES.md#P04)), resolvendo o caso de itens que entraram na mochila via baús/crafting sem passar pelo *Remote Pickup*.
2. **Cotas opcionais de estoque na mochila (`StockLimit`):**
   - **No Remote Deposit (*Manter mínimo*):** opção "Manter `X` na mochila" (padrão `0` = deposita tudo que passar no filtro). Ex.: manter sempre 64 tochas ou 16 pérolas do Ender na mochila e depositar apenas o excedente na rede!
   - **No Remote Restock (*Limitar máximo*):** opção "Abastecer até `X` por item na mochila" (padrão ilimitado = comportamento atual até encher a mochila). Ex.: manter até 128 foguetes ou 64 andaimes na mochila sem deixar o Restock preencher 30 slots vazios com o mesmo bloco!

## 2. Premissas aplicáveis

[P01](../../UPGRADES.md#P01), [P03](../../UPGRADES.md#P03), [P04](../../UPGRADES.md#P04), [P06](../../UPGRADES.md#P06), [P08](../../UPGRADES.md#P08), [P09](../../UPGRADES.md#P09), [P10](../../UPGRADES.md#P10), [P11](../../UPGRADES.md#P11) e [P12](../../UPGRADES.md#P12).

## 3. Estado atual, APIs verificadas e contratos propostos

- **Já existente no addon:**
  - `DepositService`, `ItemTransferService` (com custódia F03), `RestockService`, `RestockTransferService` (com continuação F04 e orçamento de lotes), `StorageTransferGuard` e wrappers/containers/abas de Deposit e Restock nos três targets.
- **Verificado nos JARs fixados:**
  - `ITickableUpgrade` já é usado por Pickup/Magnet/Refill/Feeding/Alchemy/Pump; adicioná-lo aos wrappers de Deposit e Restock não altera IDs nem conflitos.
  - `BackpackContainer.removed(Player)` / ciclo de fechamento do menu do Sophisticated permite disparar `ON_CLOSE` no servidor de forma limpa e determinística.
- **Contratos novos propostos:**
  - Em `common`:
    - `TransferTriggerMode` (`MANUAL`, `ON_CLOSE`, `AUTO_PERIODIC`).
    - `DepositQuotaPlanner` (dado o total atual de cada identidade na mochila e o mínimo `keepAmount`, calcula exatamente quanto de cada slot pode ser ofertado ao depósito sem violar o mínimo).
    - `RestockQuotaPlanner` (dado o total atual de cada identidade na mochila e o teto `maxAmount`, calcula o déficit exato a puxar da rede, somando apenas até atingir o teto).
    - `AutoTransferBackoff` (cooldown progressivo quando a rede está offline, cheia ou sem itens elegíveis — evitando consultas repetitivas a cada ciclo).

## 4. Arquitetura e implementação

- **Persistência compatível com saves antigos ([P11](../../UPGRADES.md#P11)):**
  - Campos novos opcionais nos componentes/NBT de `RemoteDepositUpgradeWrapper` e `RemoteRestockUpgradeWrapper`:
    - `triggerMode`: ausente → `MANUAL`.
    - `stockQuota`: ausente ou `0` → sem cota (comportamento original).
  - Nenhum upgrade antigo sofre alteração de comportamento ao atualizar o mod.
- **Orçamento reduzido no modo `AUTO_PERIODIC` ([P11](../../UPGRADES.md#P11)):**
  - Diferente do clique manual (que no Restock suporta até 1.024 lotes pela F04), cada tick do modo `AUTO_PERIODIC` processa um orçamento pequeno e constante (ex.: até 4–8 stacks por ciclo, cooldown base de 60–100 ticks) para manter impacto próximo de zero no TPS do servidor.
  - Em `AUTO_PERIODIC`, o modo silencioso nunca envia mensagens de chat nem action bar a cada ciclo ([P11](../../UPGRADES.md#P11)).
  - Se `RemoteDepositUpgrade` e `RemoteRestockUpgrade` estiverem **ambos** na mesma mochila em modo `AUTO_PERIODIC` com filtros sobrepostos, detectar/mitigar ping-pong:
    - Exigir que `Restock` respeite sua cota e documentar claramente a combinação; opcionalmente impedir depósito automático de um item cuja cota de Restock na mesma mochila ainda não foi superada (ou aplicar cooldown/prioridade limpa).
- **Controles na GUI:**
  - Botão cíclico compacto `16×16` ao lado do botão principal na aba: **Manual / Ao fechar / Automático** (com ícones e tooltips claros).
  - Controle compacto de cota (`0 / 64 / 128 / 256 / 512 / ...` via scroll/clique, igual ao controle numérico do Alchemy/Refill).
- **Compatibilidade multiloader:**
  - `common`: `TransferTriggerMode`, `DepositQuotaPlanner`, `RestockQuotaPlanner`, `AutoTransferBackoff`.
  - `1.20.1/forge`, `1.21.1/neoforge`, `26.1.2/neoforge`: adaptação dos serviços existentes `DepositService`/`RestockService` para receber `QuotaPolicy` e `TransferBudget`, mantendo todos os guards, custódias F03/F04 e transações 26.1.2.

## 5. Matriz de compatibilidade por backend

| Backend | Suporte | Observações |
| --- | --- | --- |
| Todos (AE2, RS, Tom's, ID, SCC) | Sim | Reaproveita integralmente os adaptadores já validados; `AUTO_PERIODIC` aplica backoff automático quando o backend retorna sem alcance/energia/espaço. |

## 6. Fluxo operacional, falhas e ciclo de vida

1. **Disparo:**
   - `MANUAL`: clique na aba (ou keybind) → orçamento completo + feedback na aba/action bar.
   - `ON_CLOSE`: fechamento do `BackpackContainer` no servidor → valida `ServerPlayer` e habilitação → executa com orçamento moderado, silencioso.
   - `AUTO_PERIODIC`: `ITickableUpgrade.tick` → só executa com `ServerPlayer` válido (portador ou jogador elegível próximo em mochila colocada, conforme [P04](../../UPGRADES.md#P04)), cooldown zerado e sem quarentena ([P09](../../UPGRADES.md#P09)).
2. **Aplicação de cotas:**
   - **Deposit:** agrega contagem inicial de cada identidade na mochila, subtrai `keepAmount` e limita a oferta total daquela identidade ao excedente `max(0, total - keepAmount)`.
   - **Restock:** agrega contagem inicial de cada identidade na mochila e limita a extração da rede a `max(0, maxAmount - total)` (respeitando também a capacidade real da mochila).
3. **Falhas e quarentena:** usa exatamente os mesmos checkpoints F03/F04 já implementados; qualquer estado `IN_FLIGHT`/quarentena pausa imediatamente o disparo automático até resolução.

## 7. Etapas de entrega e gates de validação

- [ ] Implementar `DepositQuotaPlanner`, `RestockQuotaPlanner`, `AutoTransferBackoff` e testes unitários em `common`.
- [ ] Integrar `TransferTriggerMode` e cotas em `DepositService`, `RestockService`, wrappers, containers e abas nos três targets.
- [ ] Atualizar [DEPOSIT.md](../../upgrades/DEPOSIT.md) e [RESTOCK.md](../../upgrades/RESTOCK.md) ao implementar.
- [ ] Regressões automatizadas: migração de upgrades antigos (padrão `MANUAL` + sem cota), Deposit mantendo exatamente `keepAmount` com stacks distribuídas em múltiplos slots, Restock parando exatamente em `maxAmount`, `ON_CLOSE`, `AUTO_PERIODIC` com backoff, quarentena pausando automação e ausência de ping-pong com filtros combinados.
- [ ] **Validação manual em jogo ([P12](../../UPGRADES.md#P12)):** testar nos cinco backends em single player e servidor dedicado com mochilas carregadas e colocadas.

## 8. Decisões em aberto

1. **Cota global vs. por slot de filtro:** uma cota global única por upgrade (ex.: "manter até 128 de cada item do filtro" / "deixar pelo menos 64 de cada item") resolve 90% dos casos com UI limpa, ou você prefere cota configurável por slot individual de filtro?
2. **Modos de disparo:** manter os 3 modos (`MANUAL`, `ON_CLOSE`, `AUTO_PERIODIC`) ou simplificar para apenas 2 (`MANUAL` e `AUTO_PERIODIC`)?
3. **Proteção contra ping-pong (Deposit + Restock automáticos na mesma mochila):** vale adicionar uma regra explícita que proíbe o Deposit automático de enviar itens que também estão configurados como alvo de Restock abaixo da cota na mesma mochila?
