# Porte NeoForge 26.3

Plano escrito em 2026-12-25, antes da implementação, e atualizado com o que a execução mostrou. O resultado de cada etapa fica em [Evidências](#evidências). Premissas aplicáveis: P01–P12 de [UPGRADES.md](UPGRADES.md) e os 13 planos individuais em [upgrades/](upgrades/).

## Escopo aprovado

Decisão do usuário em 2026-12-25: portar para Minecraft 26.3, **somente NeoForge**, **sem Refined Storage e sem SCC**, com todos os upgrades e os backends que têm versão publicada.

| Incluído | Fora |
| --- | --- |
| 13 upgrades: Deposit, Restock, Pickup, Magnet, Refill, Feeding, Alchemy, Pump, XP Pump, Auto-Smelting, Crafting, Battery, Terminal | Refined Storage, Refined Types, RS Infinity Booster e SCC: sem versão 26.3 |
| Applied Energistics 2, Tom's Simple Storage, Integrated Dynamics + Tunnels (Terminals e Crafting opcionais) | Applied Flux: sem versão 26.3 |
| AE Infinity Booster, JEI, variantes visuais de mochila | Fabric e Forge: o Sophisticated não os publica para 26.x |
| Suíte JUnit + GameTest + smoke de cliente | Migração de mundos, bump de versão, commit e publicação |

### Dependências fixadas

Disponibilidade consultada em 2026-12-25 no Modrinth e no CurseForge. Arquivos e SHA-256 em `targets/26.3/dependencies.lock.json` e `integrated-dependencies.lock.json`.

| Mod | Versão | Canal |
| --- | --- | --- |
| NeoForge / Java / ModDevGradle | 26.3.0.119 / 25 / 2.0.151 | release |
| Sophisticated Core / Backpacks | 1.5.53.2547 / 3.26.30.2302 | release |
| AE2 / GuideME | 26.3.3-alpha / 26.3.7-alpha | alpha |
| Tom's Simple Storage | 2.12.4 | release |
| Cyclops Core / Common Capabilities | 1.30.0-1260 / 2.11.8-404 | beta |
| Integrated Dynamics / Tunnels / Terminals / Crafting | 1.33.4-2454 / 1.9.6-836 / 1.7.0-1126 / 1.4.7-900 | beta |
| AE Infinity Booster / JEI | 2.1.2 / 31.25.0.136 | release / beta |

Integrated Dynamics 1.33.4 tem número menor que o mínimo 1.37.1 do 26.1.2, mas é outra linha de versões. O commit de `master-26.4` com `mod_version=1.33.4` e `minecraft_version=26.3` (`25ac1806`, seis minutos antes da publicação) descende da correção de reanexação de partes (#1786). A prova exigida é o teste de reinício da etapa 5.

## O que muda na 26.3

Levantado compilando o target 26.1.2 contra os JARs fixados e lendo os primers [26.2](https://docs.neoforged.net/primer/docs/26.2/) e [26.3](https://docs.neoforged.net/primer/docs/26.3/).

| # | Mudança | Impacto | Tratamento |
| --- | --- | --- | --- |
| M1 | NeoForge removeu `IItemHandler`, `IFluidHandler`, `IFluidHandlerItem`, `ItemStackHandler`, `FluidTank` e `BucketPickupHandlerWrapper` | 21 classes de produção e 6 de teste não compilam | Contratos próprios `ItemSlots` e `FluidTanks` (abaixo) |
| M2 | GLFW deu lugar a SDL: botão esquerdo é 1 (era 0) e direito é 3 (era 1) | **Compila e quebra em silêncio**: cliques do Terminal, do seletor de receitas e dos controles | Tradução única em `MouseButtons`; nenhum literal numérico fora dela |
| M3 | Teclas agora são scancodes SDL | `CraftingRecipeSelector` usa `GLFW_KEY_PAGE_*` | `InputConstants.KEY_PAGEUP/KEY_PAGEDOWN` |
| M4 | SDL só entrega texto quando o widget avisa o foco | Busca do Terminal e do seletor podem não receber digitação | Conferir se `TextBox` do Sophisticated avisa; avisar no nosso código se não |
| M5 | Pipeline de renderização (renderpearl) e quads de item (`ItemQuads`) | Animação de vínculo, variantes de mochila, mixins de cliente | Adaptar aos JARs; provar com o smoke de cliente |
| M6 | Sem Applied Flux | `AppliedFluxEnergyAccess` não compila | Remover do target; Battery no AE2 usa só a energia da rede |

Mudanças que só apareceram durante a execução:

| # | Mudança | Tratamento |
| --- | --- | --- |
| M7 | `ModConfig.Type.SERVER` virou `SYNCED`, e o arquivo passou de `-server.toml` para `-synced.toml` | O valor de `networkReserveRatio` de uma instalação 26.1.2 não é lido no 26.3; documentado na página de configuração |
| M8 | A config dos mods da Cyclops também virou `SYNCED` e só é lida ao iniciar o servidor | As fixtures definem o consumo de energia depois do início do servidor |
| M9 | `ItemStacksResourceHandler` devolve cópias | Testes gravam a pilha de volta no slot; a produção já usava as fachadas |
| M10 | `Recipe.CODEC` devolve `Holder<Recipe>`; blocos não têm mais codec | Ajuste nos testes de receita e na fixture de recursos |

### Contratos internos `ItemSlots` e `FluidTanks` (M1)

O 26.1.2 já usa `ResourceHandler` com transações para acessar a mochila; `IItemHandler`/`IFluidHandler` restaram apenas como fachada **síncrona** entre os nossos serviços ([PORT_26_1_2](PORT_26_1_2.md)). O porte troca o tipo da fachada, não a semântica:

- `storage/ItemSlots` e `storage/FluidTanks` (com `Action SIMULATE/EXECUTE`) têm os mesmos métodos e contratos que os serviços consomem hoje.
- `LocalItemAccess`, `LocalFluidAccess` e as demais fachadas passam a implementá-los. Cada transação continua fechando antes de qualquer chamada a backend (P08).
- Baldes, tanques vizinhos e blocos do mundo passam pelas APIs `ResourceHandler`/`ItemAccess` do NeoForge.
- Reescrever os serviços sobre transações foi descartado: mudaria a custódia de P08/P09 no mesmo passo do porte.

### Backends ausentes

- Os adaptadores de RS e SCC não entram no target nem nos registries.
- Vínculos `refinedstorage`/`scc` continuam legíveis e respondem `BACKEND_MISSING` (P02). Texturas, traduções e índices visuais 1–6 permanecem, para que o estado visual e o formato não divirjam entre targets (P07).
- Receitas de variante `rs`/`scc` ficam inativas pela condição `mod_loaded`.

## Etapas

| Etapa | Entrega | Gate |
| --- | --- | --- |
| 1. Target | `targets/26.3`, manifestos, `gradle/audited-dependencies.gradle` por versão, raiz, `.vscode`, CI e pipeline | Dependências verificadas por hash |
| 2. Produção | M1–M6 e mixins | `compileJava` e JAR verificado |
| 3. JUnit | Suíte portada + casos novos | Todos os perfis, zero skips |
| 4. GameTests | Redes reais dos três backends | Lista exata de cenários por perfil |
| 5. Reinício | Dois processos no mesmo mundo | `prepare` e `verify` |
| 6. Cliente | Smoke automatizado com o jogo aberto | Relatório e capturas revisadas |
| 7. Regressão e docs | 26.1.2 continua passando; README, arquitetura, portal | Perfis 26.1.2 e build do portal |

## Casos de teste

"100% do que temos" significa: todo teste do 26.1.2 que não depende de RS/SCC existe no 26.3, todo upgrade é exercitado em todo backend suportado, e funções que hoje não tinham teste nativo ganham um. Não é uma meta de cobertura de linhas.

### Perfis

`none`, `ae2`, `toms`, `dynamics`, `integrated`, `terminals`, `full`, `all`. Os perfis `rs` e `scc` não existem no target e devem falhar com erro claro.

### JUnit

Baseline 26.1.2: 116 testes por perfil, 118 em `scc`/`all`.

| Origem | Testes |
| --- | --- |
| Portados sem mudar asserções | 113 por perfil |
| Removidos com o backend | `SccAccessPolicyTest` (3), `SccNativeContractTest` (2) |

Casos novos:

| ID | Classe | Verifica |
| --- | --- | --- |
| U1 | `LocalAccessContractTest` | `ItemSlots`/`FluidTanks`: simular não altera, executar confirma, sobra exata, componentes preservados, limites respeitados |
| U2 | `MouseButtonsTest` | 1→primário, 3→secundário, demais ignorados; mapeamento chega às ações do Terminal |
| U3 | `StorageAdapterRegistryTest` | Conjunto exato por perfil, sem RS/SCC; vínculo para eles responde `BACKEND_MISSING` e é preservado |

Os testes de `common` (Java 17) continuam compartilhados e passam pelo target.

### GameTests

Upgrade × backend, com blocos e topologias reais. `P` = também em mochila colocada; `M` = também com "Mochila primeiro".

| Cenário | AE2 | Tom's | Integrated |
| --- | --- | --- | --- |
| deposit `P`, restock `P` | sim | sim | sim |
| pickup, magnet, refill, feeding, alchemy, auto_smelting `M` | sim | sim | sim |
| crafting `P` `M` | sim | sim | sim |
| pump, xp_pump `M` | sim | recusa de fluidos | sim |
| access_contract (alcance, dimensão, chunk, energia, permissão) | sim | sim | sim |
| terminal_native | sim | sim | sim |
| battery (**novo** em AE2 e Tom's) | `battery_network_ae2` | `battery_unsupported_toms_storage` | `battery_stored_integrateddynamics` e `integrated_energystoredbattery` |

Demais cenários:

- Todos os perfis: `profile`, 11 de Terminal em rede de memória, e os novos `absent_backends` (vínculos RS/SCC preservados e inertes) e `variant_recipes` (só variantes de mods carregados).
- Integrated: os 15 contratos nativos existentes.
- `all`: 24 por backend × 3 = 72, + 1 `profile` + 14 Terminal + 15 Integrated + 3 battery + 2 novos comuns = **107**.
- Sai `battery_stored_refinedstorage`: não há célula de FE publicada para 26.3.

### Reinício

`restart_ae2`, `restart_toms_storage`, `restart_integrateddynamics` e `profile`, em `prepare` e `verify`.

### Smoke de cliente (novo)

O 26.1.2 não tem nenhum teste automatizado de cliente, e M2–M5 só aparecem nele. `ClientSmoke` abre o jogo real com todos os backends e o AE Infinity Booster, joga um roteiro num mundo novo, grava capturas e `report.json` e fecha. Fica no source set `gameTest`, para reutilizar as redes reais dos GameTests, e não entra no JAR.

- **Entrada:** `SmokeInput` põe eventos de mouse, tecla, roda e texto na fila do SDL, então o caminho inteiro do jogo é exercitado, não só os nossos métodos.
- **Conferência:** o estado é lido no cliente e no servidor integrado; os desenhos são comparados por pixel.
- **Execução:** `gradlew.bat :neoforge:runClientSmoke -PbackendProfile=all` em `targets/26.3`, cerca de 1 min 20 s. A tarefa falha se alguma das 54 verificações falhar ou faltar. Precisa de tela, então não faz parte de `check` nem do CI.

| ID | Verifica |
| --- | --- |
| C1 | Todos os mods carregados, os 12 mixins aplicados, mundo aberto com as três redes ativas e nenhum aviso ou erro do addon no log |
| C2 | Os 13 upgrades sem vínculo e vinculados a AE2, Tom's e Integrated têm desenhos distintos e nenhuma textura ausente |
| C3 | As 13 abas abrem por clique no ícone e são desenhadas |
| C4 | Terminal nas três redes: digitação filtra, clique direito limpa a busca, esquerdo pega 64, direito pega metade e devolve um, Shift + clique leva 64 ao inventário, sempre com a contagem exata na rede; a roda rola uma lista maior que o painel |
| C5 | Crafting: a lista abre, Page Up/Down e a roda rolam, a busca digita e apaga, o clique escolhe e Fetch ingredients tira da rede só os ingredientes |
| C6 | Os controles de cada aba respondem aos botões esquerdo e direito, inclusive os que só aparecem em um modo, e o servidor guarda o que o cliente mostra; no XP Pump, guardar e retirar conservam os pontos |
| C7 | A animação de vínculo muda de quadro e termina no ícone vinculado; as variantes aparecem no slot, no mundo e na mão |
| C8 | Infinity Card alcança qualquer distância na mesma dimensão; Dimension Card, qualquer dimensão; sem card, o alcance normal vale |

### Não automatizado

Multiplayer com dois clientes, permissões entre jogadores reais e sensação de uso continuam exigindo validação manual (P12).

## Riscos

- AE2 é alpha e Integrated é beta nesta versão: APIs podem mudar entre builds, por isso os JARs são fixados por hash.
- Em janelas pequenas (640 × 400 pixels de GUI), a barra de busca do JEI cobre o fim de abas altas, como o botão Fetch ingredients do Crafting. O posicionamento do JEI é idêntico no 26.1.2, então não é efeito do porte.
- Sem Refined Storage até o upstream portar; os mantenedores afirmaram em [19/12/2026](https://github.com/refinedmods/refinedstorage2/issues/1446) que não há planos.

## Evidências

Execuções de 2026-12-25 em Windows 11, com os JARs fixados.

### 26.3 — `:neoforge:check` nos 8 perfis

| Perfil | JUnit | GameTests | JAR verificado |
| --- | --- | --- | --- |
| none | 123 | 14 | sim |
| dynamics | 123 | 14 | sim |
| ae2 | 123 | 40 | sim |
| toms | 123 | 40 | sim |
| integrated | 123 | 55 | sim |
| terminals | 123 | 55 | sim |
| full | 123 | 55 | sim |
| all | 123 | 107 | sim |

Nenhuma falha e nenhum teste pulado. O perfil `all` também passou nas duas fases de reinício (`prepare` e `verify`), cada uma com as três redes e o perfil.

O 26.1.2 tem 116 testes JUnit por perfil. Dos 116, 113 foram portados com as mesmas asserções e 3 saíram com o SCC; 10 são novos (U1–U3).

As tarefas da raiz `check-neoforge-26.3-none`, `verify-neoforge-26.3` e `verify-neoforge-26.1.2` também passaram. O workflow de CI foi alterado, mas ainda não rodou no GitHub.

### 26.3 — cliente real

`runClientSmoke`: 54 de 54 verificações. As capturas dos ícones, das 13 abas, do Terminal nas três redes, do Crafting, da animação e das variantes foram revisadas visualmente.

### Paridade com o 26.1.2

Comparação pelos nomes nos relatórios das duas versões, perfil `none` para JUnit e `all` para GameTests:

- JUnit: só os 3 testes de `SccAccessPolicyTest` ficaram de fora; 10 são novos.
- GameTests: 153 no 26.1.2 e 107 no 26.3. Os 51 que saíram são todos de Refined Storage ou SCC; 5 são novos (`absent_backends`, `variant_recipes`, `battery_network_ae2`, `battery_stored_integrateddynamics`, `battery_unsupported_toms_storage`).

### Regressão do 26.1.2

O script de dependências e o verificador de JAR são compartilhados, então os 10 perfis do 26.1.2 rodaram de novo com `:neoforge:check`: 116 testes JUnit por perfil (118 em `scc` e `all`), 153 GameTests em `all`, nenhuma falha e os 10 JARs verificados.

Para Forge 1.20.1 e NeoForge 1.21.1, cujos builds não mudaram, o verificador novo e o anterior deram o mesmo resultado sobre os JARs 0.10.0 existentes. Os testes desses dois targets não foram executados de novo.

### Pendente de validação manual (P12)

- Multiplayer com dois clientes e permissões diferentes, e servidor dedicado com cliente remoto.
- Uso prolongado em jogo normal e combinação com outros mods.
- Abrir um mundo do 26.1.2 no 26.3 não foi testado e está fora do escopo.
