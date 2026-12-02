# Suporte a EMI e REI no Remote Crafting — plano de implementação

> **Tema:** [Qualidade de Vida (QoL) & Fluxo](../QOL.md) · **Estado:** proposto (não implementado)

## 1. Objetivo e comportamento

Estender a integração de visualizadores de receitas do [Remote Crafting](../../upgrades/CRAFTING.md) — hoje implementada apenas para **JEI** — adicionando plugins opcionais leves para **EMI** e **REI**, aproveitando integralmente a camada neutra `RecipeViewerAdapter` / `RecipeViewerIntegrationRegistry` / `RecipeTransferRequest` / `CraftingFillEngine` já construída em `common`.

Comportamento previsto (paridade total com o fluxo JEI já aprovado):
- **Clique normal no botão `+` (transferir receita):** delega primeiro ao comportamento local do Sophisticated/visualizador; se faltar ingrediente localmente e o `RemoteCraftingUpgrade` possuir endpoint vinculado, envia `RecipeTransferRequest(recipeId, SINGLE)` pelo canal nativo do container ao servidor, que busca o déficit na mochila, inventário do jogador e rede vinculada.
- **Shift + Clique no `+` (transferir lote):** com endpoint vinculado, solicita `RecipeTransferRequest(recipeId, MAX)` no servidor para preencher o maior lote possível respeitando limites de stack, prioridade e recuperação segura ([P08](../../UPGRADES.md#P08)).
- **Feedback visual de disponibilidade (quando suportado pelo visualizador):**
  - No **EMI**, implementar `EmiRecipeHandler` para `BackpackContainer` de modo que o EMI reconheça a aba de Remote Crafting aberta, saiba quando a transferência remota é aplicável e oculte/mostre os controles manuais respeitando `[crafting] manualControls` (`AUTO` / `SHOW` / `HIDE`).
  - No **REI**, implementar `TransferHandler` para `BackpackContainer` respeitando a mesma regra de ativação e visibilidade `manualControls`.
- **Zero dependência obrigatória ([P01](../../UPGRADES.md#P01)):** EMI e REI são exclusivamente `compileOnly` / opcionais em runtime e **nunca** são empacotados no JAR distribuído; o mod inicia normalmente com nenhum visualizador, apenas um deles ou combinações (ex.: JEI + EMI juntos!).

## 2. Premissas aplicáveis

[P01](../../UPGRADES.md#P01), [P04](../../UPGRADES.md#P04), [P06](../../UPGRADES.md#P06), [P08](../../UPGRADES.md#P08), [P10](../../UPGRADES.md#P10), [P11](../../UPGRADES.md#P11) e [P12](../../UPGRADES.md#P12).

## 3. Estado atual, APIs verificadas e contratos propostos

- **Já existente no addon (confirmado no código em `common/` e `targets/`):**
  - Em `common`: `RecipeTransferRequest` (`recipeId` + `SINGLE`/`MAX`), `RecipeViewerAdapter`, `RecipeViewerIntegrationRegistry`, `ManualControlsPreference` (`AUTO`/`SHOW`/`HIDE`) e `CraftingFillEngine`.
  - Em cada target: `RemoteCraftingJeiPlugin`, `RemoteCraftingFill`, `RemoteCraftingUpgradeContainer` (já recebe e valida pedidos `SINGLE`/`MAX` no servidor, independente de qual visualizador os enviou!) e `CraftingClientConfig`.
- **Pontos a auditar nos JARs de EMI e REI por target antes de codar ([P01](../../UPGRADES.md#P01)):**
  - **1.20.1 (Forge):** versões estáveis disponíveis de EMI Forge 1.20.1 e REI Forge 1.20.1; anotação `@EmiEntrypoint` e `@REIPluginClient`.
  - **1.21.1 (NeoForge):** versões estáveis disponíveis de EMI NeoForge 1.21.1 e REI NeoForge 1.21.1.
  - **26.1.2 (NeoForge):** verificar quais visualizadores (EMI e/ou REI) possuem builds oficiais publicadas para Minecraft 26.1.2! Caso algum deles ainda não exista em 26.1.2, o adaptador daquele target fica explicitamente condicionado à disponibilidade do ecossistema, sem bloquear os demais targets.
- **Contratos novos propostos:**
  - Em `common`: ajuste mínimo em `RecipeViewerIntegrationRegistry` (se necessário) para suportar **múltiplos adaptadores simultâneos** (caso muito comum em modpacks que rodam **EMI + JEI juntos**, evitando conflito de prontidão em `manualControls = AUTO` e evitando registro duplicado).
  - Por target:
    - `client/emi/RemoteCraftingEmiPlugin` + `RemoteCraftingEmiRecipeHandler` (isolado em pacote próprio, carregado apenas pelo entrypoint do EMI).
    - `client/rei/RemoteCraftingReiPlugin` + `RemoteCraftingReiTransferHandler` (isolado em pacote próprio, carregado apenas pelo entrypoint do REI).

## 4. Arquitetura e implementação

- **Isolamento estrito de classes opcionais ([P01](../../UPGRADES.md#P01)):**
  - Nenhuma classe fora de `client/emi/` pode importar `dev.emi.emi.*`.
  - Nenhuma classe fora de `client/rei/` pode importar `me.shedaniel.rei.*`.
  - O servidor continua 100% agnóstico ao visualizador: recebe o mesmo pedido de preenchimento no `RemoteCraftingUpgradeContainer` e executa a mesma validação de sessão, receita e `CraftingFillEngine`.
- **Convivência JEI + EMI:**
  - Muitos modpacks 1.20.1/1.21.1 instalam EMI junto com JEI (para compatibilidade de plugins).
  - Quando EMI está ativo junto com JEI, garantir que:
    1. Ambos se registrem de forma limpa em `RecipeViewerIntegrationRegistry` com prioridades/identificadores distintos.
    2. `manualControls = AUTO` considere o visualizador "pronto" se **qualquer** adaptador ativo estiver pronto para o `BackpackContainer` aberto.
    3. Não ocorram envios duplicados do mesmo clique `+`.
- **Manutenção de `verifyForgeProductionJar` / verificadores de empacotamento:**
  - Garantir que nenhum JAR/classe de EMI ou REI seja sombreado ou incluído nos artefatos finais, e que testes de inicialização sem EMI/REI continuem verdes nos três targets.

## 5. Matriz de compatibilidade por plataforma e visualizador

| Target | JEI | EMI | REI | Observações |
| --- | --- | --- | --- | --- |
| Forge 1.20.1 | Implementado (`15.56.0.205`) | Planejado | Planejado | Fixar JARs/versões em `libs/README.md` e `gradle.properties` na etapa de auditoria. |
| NeoForge 1.21.1 | Implementado (`19.64.0.455`) | Planejado | Planejado | Prioridade alta (EMI é muito adotado em modpacks NeoForge 1.21.1). |
| NeoForge 26.1.2 | Implementado (`29.47.0.110`) | Condicional à disponibilidade oficial | Condicional à disponibilidade oficial | Implementar assim que existirem builds estáveis para 26.1.2. |

## 6. Fluxo operacional, falhas e ciclo de vida

1. No boot do cliente, o entrypoint do EMI e/ou REI registra seu `RecipeViewerAdapter` no `RecipeViewerIntegrationRegistry`.
2. Quando o jogador abre a aba `RemoteCraftingUpgradeTab`, a aba consulta `RecipeViewerIntegrationRegistry.isAnyReady(...)` para aplicar `manualControls` (`AUTO`/`SHOW`/`HIDE`).
3. Ao clicar em `+` (ou Shift + `+`) no EMI/REI:
   - O handler confirma que o menu aberto é `BackpackContainer`, que a aba de `RemoteCraftingUpgrade` está aberta e que a receita corresponde a crafting 3×3 (`RecipeType.CRAFTING`).
   - Sem vínculo: preserva o comportamento nativo do visualizador/Sophisticated.
   - Com vínculo: envia `RecipeTransferRequest` (`SINGLE` ou `MAX`) ao servidor via `RemoteCraftingUpgradeContainer`.
4. Se o runtime do visualizador recarregar ou encerrar, o adaptador limpa seu estado de prontidão e a aba reexibe os controles manuais automaticamente em modo `AUTO`.

## 7. Etapas de entrega e gates de validação

- [ ] Auditar versões oficiais de EMI e REI disponíveis para 1.20.1, 1.21.1 e 26.1.2 e registrar dependências fixadas.
- [ ] Atualizar `RecipeViewerIntegrationRegistry` (e testes unitários em `common`) para convivência multi-adaptador (JEI + EMI simultâneos).
- [ ] Implementar `RemoteCraftingEmiPlugin` e testes/verificadores de isolamento nos targets suportados.
- [ ] Implementar `RemoteCraftingReiPlugin` e testes/verificadores de isolamento nos targets suportados.
- [ ] Conferir ausência de vazamento de classes opcionais no perfil mínimo (`none`) e no `verifyForgeProductionJar`.
- [ ] **Validação manual em jogo ([P12](../../UPGRADES.md#P12)):** testar separadamente com só EMI, só REI, JEI + EMI juntos e nenhum visualizador instalado (incluindo `AUTO`/`SHOW`/`HIDE`, `SINGLE`/`MAX`, receitas shaped/shapeless e servidor dedicado).

## 8. Decisões em aberto

1. **Prioridade entre EMI e REI:** vale entregar **EMI primeiro** (maior demanda atual em NeoForge 1.21.1 e Forge 1.20.1) e **REI na sequência**, ou ambos juntos no mesmo ciclo?
2. **Prévia de ingredientes disponíveis da rede no EMI/REI:** na v1, manter o comportamento enxuto e sem overhead de rede (mesmo modelo do plugin JEI atual: o `+` delega a verificação/extração real ao servidor), ou avaliar no futuro sincronizar disponibilidade para pintar os slots do EMI de verde quando o item está na rede? *(Obs.: pintar slots exigiria sincronizar um catálogo de estoque da rede — o que combina naturalmente com o protocolo do [Remote Terminal](../novos/TERMINAL.md)!)*
