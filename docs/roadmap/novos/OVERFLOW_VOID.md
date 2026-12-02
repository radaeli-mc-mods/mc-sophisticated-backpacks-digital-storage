# Remote Overflow Void — plano de implementação

> **Tema:** [Novos Upgrades Exclusivos de Storage Digital](../NOVOS.md) · **Estado:** proposto (não implementado)

## 1. Objetivo e comportamento

Adicionar `remote_void_upgrade` (namespace `sophisticated_backpacks_digital_storages_expansion`). Resolve um dos problemas mais frequentes de quem usa `Remote Pickup` e `Remote Magnet`: impedir que itens abundantes (cobblestone, deepslate, netherrack, terra, drops de mob farm) lotem a mochila ou os discos da rede digital, **descartando o excesso de forma inteligente com base no estado real da rede vinculada**.

Modos de descarte previstos:
- **Modo 1 — Excedente de rede cheia (`NETWORK_FULL`):** quando um item elegível pelo filtro tenta entrar na mochila (ou sobra após `Remote Pickup`/`Remote Magnet` falhar em inserir na rede porque a rede está cheia), descarta o item somente se a rede vinculada estiver **acessível** e **sem espaço para ele** (simulação de inserção aceita 0). Se a rede estiver **offline, sem energia ou fora de alcance**, **NÃO descarta nada** (fail-safe absoluto!).
- **Modo 2 — Acima da cota na rede (`STOCK_THRESHOLD`):** descarta o item elegível somente quando a rede vinculada estiver acessível e **já contiver pelo menos `N` unidades** daquele item (ex.: presets rápidos `64`, `512`, `1.024`, `4.096`, `16.384`, `65.536` ou ajuste fino).
- **Modo 3 — Presença na rede (`PRESENT_IN_NETWORK`):** análogo ao `Overflow` nativo do Sophisticated, mas usando a rede vinculada como referência: descarta itens excedentes na mochila caso a rede já possua aquele item e não consiga aceitar mais (ou combinado com cota).

Regra de ouro de segurança:
- **Fail-closed:** qualquer falha de conexão (fora de alcance, sem energia, chunk descarregado, permissão negada, vínculo ausente ou backend incompatível) **desativa o descarte** e preserva os itens normalmente. O mod nunca deve apagar itens do jogador por erro ou perda momentânea de sinal.

## 2. Premissas aplicáveis

[P01](../../UPGRADES.md#P01), [P02](../../UPGRADES.md#P02), [P03](../../UPGRADES.md#P03), [P04](../../UPGRADES.md#P04), [P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07), [P08](../../UPGRADES.md#P08), [P10](../../UPGRADES.md#P10), [P11](../../UPGRADES.md#P11) e [P12](../../UPGRADES.md#P12).

## 3. Estado atual, APIs verificadas e contratos propostos

- **Já existente no addon:**
  - Consultas direcionadas por identidade com contagem `long` completa (`F06`), `StorageTarget`, `StorageTransferGuard` e contexto de pickup delimitado por `PickupContextMixin` / `RemotePickupContext`.
- **Verificado nos JARs fixados (`sophisticatedcore-1.21.1-1.5.1.2341.jar`):**
  - `VoidUpgradeWrapper` implementa `IInsertResponseUpgrade`, `IFilteredUpgrade`, `ISlotChangeResponseUpgrade`, `ITickableUpgrade` e `IOverflowResponseUpgrade`.
  - Expõe `onBeforeInsert`, `onSlotOverflow`, `onStorageOverflow`, `getFilterLogic()`, `getFluidFilterLogic()`, `shouldWorkInGUI()`, `setVoidType(VoidType)`.
- **Contratos novos propostos:**
  - Em `common`: `OverflowVoidPolicy` (avaliação pura e determinística dos modos `NETWORK_FULL`, `STOCK_THRESHOLD` e `PRESENT_IN_NETWORK`, garantindo fail-closed em qualquer conexão não acessível).
  - Por target: `RemoteOverflowVoidService` (executa consulta direcionada por identidade na rede, abre guard de entrada antes de simular inserção e devolve decisão booleana/quantidade exata a descartar).

## 4. Arquitetura e implementação

- **Item, conflitos e receita ([P06](../../UPGRADES.md#P06), [P07](../../UPGRADES.md#P07)):**
  - `RemoteVoidUpgradeItem` estendendo `LinkedStorageUpgradeItem`, limite de 1 por mochila.
  - Conflito bidirecional com `VoidUpgradeItem` básico e avançado (ou permitir convivência — ver decisões em aberto).
  - Receita padrão [P07](../../UPGRADES.md#P07) com `sophisticatedbackpacks:advanced_void_upgrade` no centro.
- **Integração com Pickup / Magnet / Inserção na mochila:**
  - Implementar `IInsertResponseUpgrade` e `IOverflowResponseUpgrade` no `RemoteVoidUpgradeWrapper`, respeitando o filtro avançado nativo (permitir/bloquear/componentes/tags) e o toggle `worksInGui` (desligado por padrão para evitar descartar itens que o jogador arrastou manualmente na mochila!).
  - **Cooperação com `RemotePickupService` e `RemoteMagnetService`:** quando `Remote Pickup` ou `Remote Magnet` tiver sobra após tentar a rede, a mochila recebe a sobra pelo fluxo normal onde `RemoteVoidUpgradeWrapper` avalia a política (evitando duplicar lógica de descarte em 3 serviços).
  - **Respeito à simulação ([P08](../../UPGRADES.md#P08)):** em `onBeforeInsert(..., simulate = true)`, retornar a estimativa sem mutar nada; no modo `NETWORK_FULL`, não depender de simulação de inserção no Tom's (ver matriz abaixo).
- **Desempenho ([P11](../../UPGRADES.md#P11)):**
  - Usar exclusivamente consulta direcionada por identidade (`F06`) — nunca tirar snapshot da rede inteira a cada item inserido!
  - Cache curtíssimo **apenas dentro da mesma operação** (nunca persistido nem compartilhado entre ticks).
- **Compatibilidade multiloader:**
  - `common`: `OverflowVoidPolicy`, presets de cota e validações.
  - `1.20.1/forge` e `1.21.1/neoforge`: implementação via `IInsertResponseUpgrade` / `IOverflowResponseUpgrade` + `RemotePickupContext` para resolver o `ServerPlayer` na coleta.
  - `26.1.2/neoforge`: compatibilizar com o modelo transacional do `InventoryHandler` e `PickupContext` do 26.1.2 para que uma transação abortada nunca considere o item descartado!

## 5. Matriz de compatibilidade por backend

| Backend | `STOCK_THRESHOLD` | `NETWORK_FULL` | Observações |
| --- | --- | --- | --- |
| AE2 | Sim | Sim | Consulta direcionada + simulação real de `MEStorage.insert`. |
| Refined Storage | Sim | Sim | Consulta direcionada + simulação nativa de `INSERT`. |
| Integrated Dynamics + Tunnels | Sim | Sim | Consulta direcionada no `IngredientChannelPositioned` + simulação nativa. |
| SCC (NeoForge) | Sim | Sim | Consulta + simulação de inserção nativa. |
| Tom's Simple Storage | Sim | Limitado (aviso claro) | Tom's tem consulta de estoque confiável pelo tracker (`STOCK_THRESHOLD` funciona 100%), mas não possui simulação pública de inserção para `NETWORK_FULL`; nesse modo deve avisar a limitação e operar em fail-closed (não descartar sem certeza). |

## 6. Fluxo operacional, falhas e ciclo de vida

1. Item entra na mochila via coleta/magnet/inserção (ou sobra de overflow) com `ServerPlayer` válido no contexto ([P04](../../UPGRADES.md#P04)).
2. Verifica habilitação, filtro nativo (allow/block/tag/NBT) e `worksInGui`. Se não casar no filtro, retorna a stack intacta imediatamente (zero custo de rede).
3. Conecta à rede vinculada dentro de `StorageTransferGuard` ([P10](../../UPGRADES.md#P10)). Se a conexão falhar por qualquer motivo (alcance, energia, permissão, chunk), retorna a stack intacta (fail-closed).
4. Avalia `OverflowVoidPolicy`:
   - `STOCK_THRESHOLD`: consulta quantidade `long` exata da identidade na rede; se `estoque >= cota`, descarta (ou descarta somente o excedente se desejado).
   - `NETWORK_FULL`: simula inserção na rede; se a rede aceitar 0 (e o backend suportar simulação confiável), descarta.
5. Nunca exige reserva persistida (não extrai itens de lugar nenhum).

## 7. Etapas de entrega e gates de validação

- [ ] Implementar `OverflowVoidPolicy` e testes unitários em `common` (todos os modos, limiares `long`, fail-closed).
- [ ] Implementar `RemoteOverflowVoidService`, item, wrapper, container, aba, receita e tags nos três targets.
- [ ] Adicionar assets visuais [P07](../../UPGRADES.md#P07) e traduções EN-US/PT-BR.
- [ ] Regressões automatizadas: descarte acima da cota, preservação abaixo da cota, rede offline/sem energia/fora de alcance preservando 100% dos itens, `worksInGui = false` protegendo arraste manual, integração com Pickup/Magnet e comportamento fail-closed no Tom's em `NETWORK_FULL`.
- [ ] **Validação manual em jogo ([P12](../../UPGRADES.md#P12)):** testar mineração pesada com Pickup/Magnet + Remote Overflow Void nos cinco backends em single player e servidor dedicado.

## 8. Decisões em aberto

1. **Cota global vs. cota por slot de filtro:** prefere uma **cota global única** na aba (mais simples e rápida de configurar, ex.: 4.096 para todos os itens do filtro) ou **cota individual por slot de filtro** (ex.: 4.096 cobblestone, 512 terra)?
2. **Suporte a fluidos:** vale incluir descarte de excedente de fluidos (como o `VoidUpgradeWrapper` nativo faz com `FluidFilterLogic`) ou manter focado apenas em itens na v1?
3. **Conflito com Void Upgrade nativo:** seguir [P06](../../UPGRADES.md#P06) (conflito bidirecional com `VoidUpgradeItem` básico/avançado) ou permitir coexistência caso o jogador queira descartar lixo incondicional localmente e excesso por cota na rede?
