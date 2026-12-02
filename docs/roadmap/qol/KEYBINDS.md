# Keybinds para Ações Rápidas — plano de implementação

> **Tema:** [Qualidade de Vida (QoL) & Fluxo](../QOL.md) · **Estado:** proposto (não implementado)

## 1. Objetivo e comportamento

Adicionar atalhos de teclado opcionais (todos **desvinculados por padrão** para evitar conflito com modpacks grandes) que permitem acionar as funções manuais mais frequentes da mochila equipada sem precisar abrir a GUI e navegar entre abas:
1. **Depósito Remoto Rápido (`quick_remote_deposit`):** executa o `DepositService` do `remote_deposit_upgrade` instalado e habilitado na mochila equipada (ou primeira mochila elegível no inventário, seguindo a mesma ordem de resolução do Sophisticated Backpacks).
2. **Abastecimento Remoto Rápido (`quick_remote_restock`):** executa o `RestockService` do `remote_restock_upgrade` instalado e habilitado na mochila elegível.
3. **Abrir Crafting Remoto (`open_remote_crafting`):** abre diretamente a mochila elegível com a aba do `remote_crafting_upgrade` já expandida e em foco (muito útil para craftar rápido em campo).
4. **Alternar prioridade / pausar remotos (opcional — ver decisões em aberto):** atalho opcional para alternar rapidamente `Remote Magnet` / `Remote Pickup` ou abrir `Remote Terminal` quando disponível.

Comportamento previsto:
- **Feedback claro e silencioso:** após Depósito Rápido ou Abastecimento Rápido, o servidor envia uma única mensagem curta na **action bar** (ex.: *"Depositados 184 itens em AE2"*, *"Nenhum item elegível"* ou o motivo explícito da falha de conexão) — zero spam no chat ([P11](../../UPGRADES.md#P11)).
- **Mesma segurança de servidor ([P03](../../UPGRADES.md#P03), [P04](../../UPGRADES.md#P04)):** o cliente envia somente o código da ação; o servidor resolve a mochila autorizada do `ServerPlayer`, valida instalação/habilitação do upgrade, respeita cooldown (ex.: 10 ticks entre acionamentos) e executa exatamente os mesmos serviços já auditados (`DepositService` / `RestockService`).

## 2. Premissas aplicáveis

[P01](../../UPGRADES.md#P01), [P03](../../UPGRADES.md#P03), [P04](../../UPGRADES.md#P04), [P06](../../UPGRADES.md#P06) *(exige exceção C2S mínima aprovada para acionamento fora do menu aberto)*, [P08](../../UPGRADES.md#P08), [P09](../../UPGRADES.md#P09), [P10](../../UPGRADES.md#P10), [P11](../../UPGRADES.md#P11) e [P12](../../UPGRADES.md#P12).

## 3. Estado atual, APIs verificadas e contratos propostos

- **Já existente no addon:**
  - `DepositService`, `RestockService`, `UpgradeOperationContext` e `RemoteCraftingUpgradeWrapper`.
  - Resolução de mochilas carregadas/equipadas usando `PlayerInventoryProvider` do Sophisticated Backpacks (já utilizada no fluxo de Pickup do target 26.1.2).
- **Verificado no Sophisticated Backpacks:**
  - `PlayerInventoryProvider.get().runOnBackpacks(player, ...)` localiza mochilas na ordem padrão (Curios/Accessories, peitoral, inventário principal), respeitando configurações nativas do Sophisticated.
  - O Sophisticated Backpacks já possui keybinds próprias (abrir mochila, ativar/desativar upgrades por slot) que usam `KeyMapping` no cliente e pacotes C2S mínimos no servidor.
- **Contratos novos propostos:**
  - Em `common`: `QuickActionType` (`DEPOSIT`, `RESTOCK`, `OPEN_CRAFTING`) e `QuickActionCooldownPolicy` (rate-limit por jogador/ação).
  - Por target:
    - Payload C2S único e minimalista `QuickActionPayload(QuickActionType)` (sem IDs de inventário ou dados confiados pelo cliente).
    - `QuickActionServerHandler` (valida `ServerPlayer` vivo/não espectador, sem menu conflitante aberto se necessário, aplica cooldown, localiza mochila elegível com o upgrade habilitado e executa o serviço).
    - `ModKeyMappings` no cliente (`RegisterKeyMappingsEvent`), categoria dedicada do addon e traduções EN-US/PT-BR.

## 4. Arquitetura e implementação

- **Resolução determinística quando o jogador carrega múltiplas mochilas:**
  - Usar a ordem oficial do `PlayerInventoryProvider` do Sophisticated Backpacks: primeiro mochila equipada (Curios/Accessories/peitoral), depois hotbar/inventário.
  - Executar na primeira mochila elegível que possua o upgrade correspondente instalado e habilitado (ou em todas que tiverem o upgrade habilitado para Deposit/Restock — ver decisões em aberto).
- **Abertura direta do Remote Crafting:**
  - Reutilizar a rotina nativa de abertura do `BackpackContainer` do Sophisticated Backpacks e, ao abrir no servidor, ativar a aba do `RemoteCraftingUpgradeWrapper` (`setOpenTabId` / equivalente nativo auditado por versão).
- **Compatibilidade multiloader:**
  - `common`: `QuickActionType` e `QuickActionCooldownPolicy`.
  - `1.20.1/forge`: `RegisterKeyMappingsEvent`, `InputEvent.Key` / `ClientTickEvent`, `SimpleChannel` C2S dedicado (1 único pacote).
  - `1.21.1/neoforge`: `RegisterKeyMappingsEvent`, `ClientTickEvent.Post`, `RegisterPayloadHandlersEvent` (`CustomPacketPayload` C2S).
  - `26.1.2/neoforge`: mesmo `CustomPacketPayload` C2S com as assinaturas de keybind e `ClientTickEvent` do 26.1.2.

## 5. Matriz de compatibilidade por backend

| Backend | Suporte | Observações |
| --- | --- | --- |
| Todos (AE2, RS, Tom's, ID, SCC) | Sim | Executa os mesmos `DepositService` / `RestockService` / `RemoteCrafting` já compatíveis com todos os cinco backends, preservando 100% das regras nativas de alcance, energia, permissões e custódia. |

## 6. Fluxo operacional, falhas e ciclo de vida

1. Cliente detecta pressionamento de keybind fora de telas de texto (`minecraft.screen == null`) e envia `QuickActionPayload(action)`.
2. Servidor valida:
   - `ServerPlayer` válido, vivo, não espectador ([P04](../../UPGRADES.md#P04)).
   - Rate-limit / cooldown por jogador (impede spam de pacotes por hold de tecla ou macro).
3. Localiza a mochila elegível via `PlayerInventoryProvider` e revalida instalação, habilitação e ausência de quarentena ([P09](../../UPGRADES.md#P09)).
4. Executa `DepositService` / `RestockService` com `StorageTransferGuard` ativo ([P10](../../UPGRADES.md#P10)) e envia mensagem curta na action bar do jogador.
5. Se nenhum upgrade correspondente estiver instalado ou habilitado, informa brevemente na action bar sem erro.

## 7. Etapas de entrega e gates de validação

- [ ] Aprovar exceção C2S mínima em [UPGRADES.md](../../UPGRADES.md#P06) para `QuickActionPayload`.
- [ ] Implementar `QuickActionType`, `QuickActionCooldownPolicy` e testes unitários em `common`.
- [ ] Implementar `ModKeyMappings`, `QuickActionPayload` e `QuickActionServerHandler` nos três targets.
- [ ] Adicionar traduções EN-US/PT-BR das teclas, categoria e mensagens de action bar.
- [ ] Regressões automatizadas: rate-limit server-side, jogador espectador/morto rejeitado, upgrade desabilitado ignorado, múltiplas mochilas, execução com custódia intacta e ausência de crash sem backends opcionais.
- [ ] **Validação manual em jogo ([P12](../../UPGRADES.md#P12)):** testar configuração de teclas no menu Controls, acionamento em campo (single player e servidor dedicado), Curios + peitoral + inventário e abertura direta do Crafting.

## 8. Decisões em aberto

1. **Múltiplas mochilas com Remote Deposit/Restock:** ao pressionar *Depósito Rápido* carregando duas mochilas com `Remote Deposit`, prefere depositar **apenas a mochila principal equipada** (mais previsível) ou **todas as mochilas carregadas** que tenham o upgrade habilitado?
2. **Lista inicial de keybinds:** começar enxuto com as 3 teclas principais (*Depósito Rápido*, *Abastecimento Rápido*, *Abrir Crafting Remoto*) ou incluir também *Abrir Terminal Remoto* / *Trocar Loadout* já previstos na arquitetura quando esses upgrades entrarem?
3. **Som de feedback:** tocar um pequeno som sutil (ex.: clique suave de UI/pickup) ao concluir depósito/restock rápido com sucesso, além do texto na action bar?
