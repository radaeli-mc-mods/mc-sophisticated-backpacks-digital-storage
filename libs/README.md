# Dependências auditadas

Cada versão tem seu próprio build e dependências fixadas. Nenhum mod de storage, Sophisticated Core/Backpacks ou GuideME é incorporado ao JAR do addon.

- Forge 1.20.1: coordenadas imutáveis em `targets/1.20.1/forge/build.gradle`.
- NeoForge 1.21.1: coordenadas em `targets/1.21.1/neoforge/build.gradle`, mais SCC 1.5.3 versionado e validado por SHA-256.
- NeoForge 26.1.2: arquivos, URLs imutáveis e SHA-256 em `targets/26.1.2/dependencies.lock.json`. Core 1.5.34.2469, Backpacks 3.26.20.2250, AE2 26.1.13-beta, RS 3.2.1, Tom's 2.10.3, SCC 1.6.5, GuideME 26.1.14-beta e os addons de energia do Remote Battery, Applied Flux 26.1-1.0.1 e Refined Types 26.1.2-1.0.3.
- NeoForge 26.3: arquivos, URLs imutáveis e SHA-256 em `targets/26.3/dependencies.lock.json`. Core 1.5.53.2547, Backpacks 3.26.30.2302, AE2 26.3.3-alpha, Tom's 2.12.4, GuideME 26.3.7-alpha e AE Infinity Booster 2.1.2. Refined Storage, Refined Types, Applied Flux, RS Infinity Booster e SCC não têm versão 26.3.
- Addons de energia em 1.20.1 e 1.21.1: Applied Flux (1.20 1.3.7, 1.21 2.1.5) e Refined Types (1.21.1 0.3.2), por coordenadas Modrinth imutáveis, somente para compilação.

## Infinity Boosters (opcionais)

AE Infinity Booster 2.1.2 e RS Infinity Booster 2.0.0 nunca entram no JAR do addon nem nos testes automatizados. O RS Infinity Booster não é redistribuído: o JAR fica fora do Git.

| Target | Compilação | Runtime no run client (`runClient`) | Demais runs (`-PinfinityBoosters`) |
| :-- | :-- | :-- | :-- |
| 1.20.1 | AE `vBYlXz92`, RS `A8nPq92k` (Modrinth) | só RS `A8nPq92k`; AE não carrega (ver nota) | idem |
| 1.21.1 | AE `o6wxxkpj` (Modrinth) | AE `o6wxxkpj`, RS `NBulw2vg` | idem |
| 26.1.2 | entradas `aeinfinitybooster` e `rsinfinitybooster` do manifesto | as mesmas | idem |
| 26.3 | entrada `aeinfinitybooster` do manifesto | a mesma, também em `runClientSmoke` | idem |

O runtime só inclui o booster cujo backend está no perfil: AE com `ae2`, RS com `refinedstorage`. `gameTest` e servidores nunca os carregam sem `-PinfinityBoosters`. Exemplo para os demais runs: `gradlew :neoforge:runServer -PbackendProfile=all -PinfinityBoosters`.

**1.20.1 (2026-12-16):** `aeinfinitybooster-forge-2.1.2+mc1.20.1` não inclui refmap (`MixinWirelessBlockEntityRemove` mira o nome SRG `m_7651_`) e não sobe num runtime de desenvolvimento com nomes Mojang. A validação manual de AE2 + AEIB nesse target é feita numa instância Forge 1.20.1 de produção com o JAR do addon, o AE2 e o AEIB.

## Target 26.1.2

Os arquivos ficam em `libs/26.1.2`. O build verifica hashes antes de compilar e baixa arquivos ausentes das origens fixadas. Também é possível copiar os JARs auditados para esse diretório; um arquivo diferente será rejeitado. Downloads não é um diretório de dependências do projeto.

SCC 1.6.5 é versionado com sua licença MIT em `26.1.2/SCC-LICENSE`, conforme o modelo de SCC 1.5.3. Os demais JARs são ignorados pelo Git e obtidos das origens do manifesto.

Perfis de runtime/testes: `none` (padrão), `ae2`, `rs`, `toms`, `scc`, `all`. `rs` e `all` também carregam o Refined Types; o Applied Flux não entra em perfil, porque exige a biblioteca `glodium`. Core/Backpacks são obrigatórios; GuideME é instalado com AE2. Todos os backends estão disponíveis para compilar, mas somente os selecionados entram no runtime.

A auditoria usa JARs exatos, `javap` e fontes geradas localmente. Código de terceiros decompilado permanece em diretórios ignorados de build e não é distribuído.

Veja [multiloader](../docs/MULTILOADER.md) e [porte 26.1.2](../docs/PORT_26_1_2.md).

## Target 26.3

Segue as regras do 26.1.2, com os arquivos em `libs/26.3` e `libs/26.3/integrated`. Nenhum JAR é versionado: todos vêm das origens fixadas. Perfis: `none` (padrão), `ae2`, `toms`, `dynamics`, `integrated`, `terminals`, `full` e `all`.

O manifesto [integrated-dependencies.lock.json](../targets/26.3/integrated-dependencies.lock.json) fixa Cyclops Core 1.30.0, Common Capabilities 2.11.8, Integrated Dynamics 1.33.4, Tunnels 1.9.6, Terminals 1.7.0 e Crafting 1.4.7. A numeração dessa linha é menor que a do 26.1.2, mas os arquivos são os publicados para 26.3. Veja o [porte 26.3](../docs/PORT_26_3.md).

## Piloto Integrated Dynamics — fase 0 (1.21.1)

O manifesto [integrated-dependencies.lock.json](../targets/1.21.1/integrated-dependencies.lock.json) fixa os seis artefatos: Cyclops Core 1.30.0 (build 1205), Common Capabilities 2.11.6, Integrated Dynamics 1.38.2, Tunnels 1.13.0, Terminals 1.11.1 e Crafting 1.8.1. Registra URLs imutáveis, SHA-256, licença MIT e sua fonte no tag correspondente, dependências obrigatórias dos metadados e módulos de compatibilidade embutidos. O módulo embutido de Dynamics exige NeoForge 21.1.238, a versão do piloto.

A partir de `targets/1.21.1`:

```powershell
.\gradlew.bat :neoforge:verifyIntegratedDependencies --console=plain
.\gradlew.bat :neoforge:verifyIntegratedDependencies --offline --console=plain
```

A tarefa baixa arquivos ausentes para `libs/1.21.1/integrated`, verifica o SHA-256 antes de promover o download e rejeita arquivos existentes divergentes. Em modo offline, um arquivo ausente causa falha. Os JARs e downloads parciais desse diretório são ignorados pelo Git. Também é possível copiar os arquivos exatos para ele antes da verificação.

Esta tarefa é explícita: a fase 0 prepara dependências e não as adiciona à compilação, aos testes, ao runtime ou ao JAR do addon. Perfis e ativação opcional pertencem à fase 1 do [plano](../docs/integrations/INTEGRATED_DYNAMICS.md). Os JARs de referência fornecidos em `libs/to-support` foram removidos após a auditoria, a pedido do usuário; seus hashes permanecem registrados no relatório. O build não depende desse diretório.

Os quatro releases Integrated foram baixados do CurseForge e comparados aos JARs fornecidos. O Modrinth oferece arquivos diferentes, inclusive com o mesmo número de versão; não substituir a origem mantendo o hash anterior. As bibliotecas faltantes foram obtidas por IDs de versão fixos do Modrinth. Evidência e baseline: [fase 0](../docs/integrations/INTEGRATED_DYNAMICS_PHASE_0.md).

## Integrated Dynamics — NeoForge 26.1.2

O manifesto [integrated-dependencies.lock.json](../targets/26.1.2/integrated-dependencies.lock.json) fixa seis artefatos oficiais com SHA-256, URLs, licenças e requisitos. A tarefa `:neoforge:verifyIntegratedDependencies` verifica os arquivos em `libs/26.1.2/integrated` antes da compilação. Os arquivos permanecem ignorados pelo Git e não entram no JAR. Veja o [registro do port](../docs/integrations/INTEGRATED_DYNAMICS_26_1_2.md).
