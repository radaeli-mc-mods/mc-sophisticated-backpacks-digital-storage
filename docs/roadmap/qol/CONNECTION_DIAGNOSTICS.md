# Diagnóstico de Conexão na GUI + Alerta de Transição de Sinal — plano de implementação

> **Tema:** [Qualidade de Vida (QoL) & Fluxo](../QOL.md) · **Estado:** proposto (não implementado)

## 1. Objetivo e comportamento

Dar visibilidade imediata e elegante ao estado real da conexão da rede vinculada — sem quebrar [P11](../../UPGRADES.md#P11) (zero spam de chat e zero varredura pesada por tick) — reduzindo confusão do jogador quando um upgrade automático pausa silenciosamente por falta de alcance, energia, permissão ou chunk descarregado.

Dois componentes complementares:
1. **Indicador de status ao vivo na aba da GUI (para todos os 9+ upgrades):**
   - Ao lado do resumo curto do vínculo em `LinkedStorageUpgradeTab`, exibir um **ícone/badge compacto** com cor semântica e tooltip detalhada:
     - **Verde — Conectado:** rede alcançável e pronta para a função do upgrade.
     - **Âmbar — Parcial / Restrito:** ex.: somente inserção ou somente extração disponível, ou reserva/quarentena pendente.
     - **Vermelho — Indisponível:** mostra a causa exata já classificada por `StorageConnection` (*Sem energia*, *Fora de alcance*, *Dimensão diferente*, *Chunk descarregado*, *Endpoint removido*, *Acesso negado*, *Mod do backend ausente* ou *Incompatível com fluidos/energia*).
     - **Cinza — Sem vínculo / Desativado.**
2. **Alerta discreto de transição de sinal fora da GUI (opcional, client config):**
   - Monitoramento leve no servidor em intervalo espaçado (ex.: a cada 40–60 ticks) apenas para mochilas carregadas com upgrades remotos **habilitados e vinculados**.
   - Dispara um aviso único na **action bar** (ou pequeno ícone discreto opcional no HUD) **somente quando o estado muda** (ex.: `CONNECTED → OUT_OF_RANGE` ou `OUT_OF_RANGE → CONNECTED`), com histerese/cooldown para nunca piscar na borda do alcance sem fio!

## 2. Premissas aplicáveis

[P01](../../UPGRADES.md#P01), [P02](../../UPGRADES.md#P02), [P03](../../UPGRADES.md#P03), [P04](../../UPGRADES.md#P04), [P06](../../UPGRADES.md#P06) *(sincronização da aba usa o próprio container; alerta fora da GUI exige payload S2C mínimo opcional)*, [P09](../../UPGRADES.md#P09), [P11](../../UPGRADES.md#P11) e [P12](../../UPGRADES.md#P12).

## 3. Estado atual, APIs verificadas e contratos propostos

- **Já existente no addon:**
  - `StorageConnection` já diferencia todos os motivos reais de falha: vínculo ausente, mod ausente, dimensão indisponível, chunk descarregado, endpoint removido, sem energia, fora de alcance, acesso negado e incompatibilidade de capacidade!
  - `LinkedStorageUpgradeContainer` e `LinkedStorageUpgradeTab` são a base compartilhada de todas as abas (exceto pequenas extensões como Crafting, que compartilham `StorageText` e `ManuallyLinkedUpgrade`).
- **Contratos novos propostos:**
  - Em `common`:
    - `ConnectionHealthState` (`UNLINKED`, `CONNECTED`, `PARTIAL_PERMISSION`, `OUT_OF_RANGE`, `NO_POWER`, `CHUNK_UNLOADED`, `WRONG_DIMENSION`, `ENDPOINT_MISSING`, `ACCESS_DENIED`, `BACKEND_MISSING`, `INCOMPATIBLE_CAPABILITY`, `QUARANTINED`).
    - `SignalTransitionTracker` (máquina de estados pura com histerese — exige `N` leituras consecutivas ou intervalo mínimo antes de notificar mudança, impedindo oscilação na fronteira do alcance).
  - Por target:
    - `ConnectionDiagnosticsService` (avalia somente conectividade/permissões da operação requerida pelo upgrade, **sem enumerar itens** nem carregar chunks — respeitando [P03](../../UPGRADES.md#P03) e [P11](../../UPGRADES.md#P11)).
    - Sincronização leve do `ConnectionHealthState` na aba aberta via dados do container (ou `DataSlot`/pacote do container Sophisticated).
    - (Fase 2 opcional) `SignalStatusPayload` S2C mínimo para o HUD/alerta de transição fora da GUI, controlado por config client-side.

## 4. Arquitetura e implementação

- **Avaliação leve no servidor ([P11](../../UPGRADES.md#P11)):**
  - **Dentro da GUI:** avaliado 1 vez ao abrir a aba e depois a cada 20 ticks apenas enquanto aquela aba específica estiver aberta. Só envia atualização ao cliente se o `ConnectionHealthState` mudar.
  - **Fora da GUI (alerta de transição):** agrupa por **endpoint único** por jogador (se o jogador tem 5 upgrades vinculados ao mesmo AE2 Access Point, faz **apenas 1 checagem** de conectividade por ciclo, nunca 5!).
  - Nenhuma checagem consulta inventário/snapshot da rede — valida exclusivamente `connect()` / `isReachable()` e permissões nativas.
- **Apresentação visual na aba (`LinkedStorageUpgradeTab`):**
  - Ícone compacto `8×8` ou `10×10` posicionado ao lado do texto de vínculo, com tooltip traduzida explicando o motivo e o que fazer (ex.: *"AE2 · Fora de alcance do Wireless Access Point"* ou *"Tom's · Esta rede não suporta fluidos"*).
  - Não altera o tamanho mínimo da aba nem cria conflitos com `FilterSlotGrid` ou `RemoteSourcePriorityButton`.
- **Configuração client-side:**
  - Adicionar seção `[diagnostics]` no arquivo `sophisticated_backpacks_digital_storages_expansion-client.toml` (já existente por causa de `CraftingClientConfig`!):
    - `showTabStatusBadge = true`
    - `signalTransitionAlert = ACTION_BAR` (`OFF`, `ACTION_BAR`, `HUD_ICON`)
- **Compatibilidade multiloader:**
  - `common`: `ConnectionHealthState`, `SignalTransitionTracker`.
  - `1.20.1/forge`, `1.21.1/neoforge`, `26.1.2/neoforge`: integração na base `LinkedStorageUpgradeTab` / `LinkedStorageUpgradeContainer` (cobrindo automaticamente todos os upgrades existentes e futuros!).

## 5. Matriz de compatibilidade por backend

| Backend | Diagnóstico detalhado | Observações |
| --- | --- | --- |
| AE2 | Completo | Distingue sem energia, sem canal/nó inativo, fora de alcance, dimensão diferente, permissão e endpoint removido. |
| Refined Storage | Completo | Distingue rede offline/sem energia, fora de alcance, permissão `INSERT`/`EXTRACT` e endpoint removido. |
| Tom's Simple Storage | Completo | Distingue terminal removido, fora de alcance/beacon/dimensão e incompatibilidade de fluidos. |
| Integrated Dynamics + Tunnels | Completo | Distingue Omni removido/desabilitado, grupo inválido, sem energia e falta de capacidade itens/fluidos. |
| SCC (NeoForge) | Completo | Distingue alcance/cobertura, permissão e endpoint removido. |

## 6. Fluxo operacional, falhas e ciclo de vida

1. Ao abrir qualquer aba de upgrade remoto, o servidor avalia `ConnectionDiagnosticsService.probe(context, requiredOps)` e sincroniza o `ConnectionHealthState` inicial.
2. Enquanto a aba permanece aberta, reavalia a cada 20 ticks e só reenvia se o enum mudou.
3. No monitoramento opcional fora da GUI, se todos os upgrades remotos estiverem desativados ou sem vínculo, o tracker fica ocioso (custo zero).
4. Ao desconectar ou trocar de mundo, o mapa transitório de `SignalTransitionTracker` do jogador é limpo automaticamente (nada é persistido em disco — [P11](../../UPGRADES.md#P11)).

## 7. Etapas de entrega e gates de validação

- [ ] Implementar `ConnectionHealthState`, `SignalTransitionTracker` e testes unitários em `common` (histerese, deduplicação por endpoint, transições).
- [ ] Integrar `ConnectionDiagnosticsService` em `LinkedStorageUpgradeContainer` / `LinkedStorageUpgradeTab` (e `RemoteCraftingUpgradeTab`) nos três targets.
- [ ] Adicionar traduções EN-US/PT-BR para todos os estados e tooltips diagnósticos.
- [ ] (Fase 2) Implementar alerta de transição de sinal e config client-side `[diagnostics]`.
- [ ] Regressões automatizadas: mapeamento correto de cada falha de `StorageConnection`, ausência de carregamento de chunks, agrupamento por endpoint e estado `QUARANTINED` tendo precedência visual.
- [ ] **Validação manual em jogo ([P12](../../UPGRADES.md#P12)):** caminhar para fora do alcance do AE2/RS/Tom's, desligar energia da rede, remover bloco de endpoint e conferir atualização ao vivo na aba e ausência de spam.

## 8. Decisões em aberto

1. **Escopo da v1:** prefere entregar primeiro apenas o **badge de status ao vivo dentro das abas da GUI** (zero networking fora da GUI, impacto imediato) e deixar o **alerta/HUD fora da GUI** para uma fase 2, ou já incluir o alerta único na action bar na mesma entrega?
2. **Padrão do alerta fora da GUI:** se incluído, o padrão deve ser `ACTION_BAR` (ligado por padrão, bem discreto) ou `OFF` (opt-in na config)?
