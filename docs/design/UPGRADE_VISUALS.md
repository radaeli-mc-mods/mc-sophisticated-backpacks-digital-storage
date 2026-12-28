# Linha visual dos upgrades remotos

Guideline visual dos upgrades remotos, aprovada a partir do piloto do Feeding em 2026-10-31. Substitui o padrão de textura anterior de [P07](../UPGRADES.md#P07). Vale para o NeoForge 1.21.1 e 26.1.2, e para o Forge 1.20.1.

![Os oito upgrades: sem vínculo e vinculados a AE2, SCC, TSS e RS](upgrade_visuals_overview.png)

## Princípios

- **O ícone é a identidade.** Cada upgrade preserva pixel a pixel o ícone central do seu sprite original (`design/upgrade-refresh/originals/`). Tudo fora dele é compartilhado.
- **Minimalismo.** As redes suportadas aparecem só em pequenos traços de cor. Nada de logos, texto ou ornamentos.
- **Estado legível no slot.** Em escala de GUI 1, deve dar para distinguir "sem vínculo" e "vinculado a quê" sem abrir tooltip.

## Anatomia (16×16)

| Região | Pixels | Conteúdo |
| --- | --- | --- |
| Aro | anel externo, `x/y = 1` e `14` | contorno `#0E1119` |
| Bisel | anel `x/y = 2` e `13` | ardósia: luz `#566679` em cima e à esquerda, sombra `#283140` embaixo e à direita, `#3A4656` nos dois cantos neutros |
| Tela | `x, y = 3..12` | área do ícone; a linha e a coluna 3 usam o tom de sombra da tela |
| Quinas | 3 pixels do aro + brilho no bisel, em cada canto | uma rede por canto |
| Ícone | pixels do original que não são o fundo `#37AE6C` | identidade do upgrade |

A margem de 1 px fora do aro continua transparente.

## Redes e cores

Cada rede tem três tons (claro, médio, escuro) e um canto fixo:

| Canto | Rede | Claro | Médio | Escuro |
| --- | --- | --- | --- | --- |
| Superior esquerdo | Applied Energistics 2 (fluix) | `#D2B4FF` | `#8F62E6` | `#583A9C` |
| Superior direito | Super Cool Calculator (dourado da marca SCC) | `#FFDF82` | `#FFC62E` | `#B8720C` |
| Inferior esquerdo | Tom's Simple Storage (carvalho) | `#D6A868` | `#A6763F` | `#6C4B27` |
| Inferior direito | Refined Storage (azul) | `#9EDCFF` | `#3D9AE2` | `#22609B` |

Desenho da quina: o pixel do canto e seus dois vizinhos no aro usam o tom médio; o terceiro pixel de cada braço, o escuro; o pixel diagonal no bisel, o claro. As quatro quinas aparecem em todos os estados.

## Estados

**Sem vínculo:** tela verde do remoto (`#37AE6C`, sombra `#2F9A5F`) e ícone nas cores originais.

**Vinculado:** tela escura (`#161B25`, sombra `#10141C`) e ícone na cor da rede. Mapeamento dos tons do ícone:

- Ícones com papéis distintos: contorno `#22162D` → escuro, preenchimento `#422B52` → médio, detalhe `#1F714B` → claro. É o caso do Feeding e do Alchemy.
- Silhuetas de um tom só (só `#22162D`): o tom médio. O escuro desapareceria sobre a tela escura. É o caso de Deposit, Restock, Pickup, Magnet, Refill e Pump.

## Animação de vínculo

Toca uma vez quando o jogador vincula o item com Shift + clique direito. Vale no slot, na mão e no mundo, e dura 1,08 s:

1. **Aro (380 ms, ease-in-out cúbico):** a cor da rede sai do canto dela e corre pelos dois lados até o canto oposto. Bordas de cima e da esquerda no tom médio; de baixo e da direita, no escuro.
2. **Tela (280 ms, ease-out cúbico):** duas frentes diagonais, do canto superior esquerdo e do inferior direito, avançam até o centro. Por onde passam, a tela assume o estado vinculado e o ícone, a cor da rede.
3. **Pausa (60 ms).**
4. **Recuo (360 ms, ease-in-out cúbico):** o aro se desfaz no sentido inverso e volta às quatro quinas.

**Troca de rede:** é a mesma sequência, partindo do sprite vinculado à rede anterior. A tela já está escura, então a diagonal só recolore o ícone.

![Transição AE2 → SCC](upgrade_visuals_transition.png)

Vincular de novo à mesma rede toca a sequência normalmente. Desvincular pela receita volta direto ao sprite sem vínculo, sem animação.

## Produção

- `design/upgrade-refresh/upgrade_visuals.py` implementa esta guideline para qualquer upgrade. A paleta e a moldura vêm de `gen_feeding.py`, e o percurso do aro, de `anim_feeding.py`.
- `design/upgrade-refresh/export_upgrades.py` grava nos recursos do NeoForge, que o Forge reutiliza no build, os sprites, os modelos e as faixas de animação dos upgrades. O ícone do Crafting usa a grade 3×3 da bancada original.
- `design/upgrade-refresh/timeline.py` guarda os tempos e easings, espelhados em `LinkedUpgradeAppearance`. `render_60fps.py <upgrade> <rede> [rede anterior]` gera uma prévia de 60 fps.
- No NeoForge 26.1.2, a propriedade de range seleciona o canvas durante a animação. Quadros pedidos durante a extração da GUI são enviados ao atlas em `RenderFrameEvent.Pre`, na thread de renderização e antes do desenho.
- Um upgrade novo precisa só do sprite original 16×16 em `originals/`, com ícone sobre o fundo `#37AE6C`, e de uma entrada em `UPGRADES` no `upgrade_visuals.py`.

A implementação em jogo está descrita em [ARCHITECTURE.md](../ARCHITECTURE.md).

## Extensão Integrated Dynamics — piloto 1.21.1 (P07)

A fase 2 acrescenta a quinta identidade sem alterar as quatro quinas ou a forma dos ícones. O piloto usa claro `#B0F2E7`, médio `#36B9B2` e escuro `#1E757B`, em ciano Menril. Apenas o estado vinculado a Integrated Dynamics tem a marca de dois pixels no aro superior: `(7,1)` claro e `(8,1)` médio. A origem da animação é `(7,1)`; tempos, easings, 25 quadros e duração de 1,08 s são preservados.

![Nove upgrades com o quinto backend no piloto](upgrade_visuals_integrated_pilot.png)

Os índices existentes permanecem 1–4; Integrated usa 5 no piloto. O canvas continua sendo selecionado por `link_frame`, independentemente do índice de rede. Existem faixas sem vínculo → Integrated, de/para todas as quatro redes e de revínculo à própria rede. O aceite visual em jogo continua separado da inspeção das imagens geradas.

O exportador agora aponta para os caminhos `targets/<versão>/<loader>/src/main/resources/assets/`, com `--target 1.21.1` ou `--target 1.20.1` e `--assets <pasta>` para staging. Reutiliza sprites idênticos de `shared`, não apaga faixas existentes e só oferece Integrated no piloto. A exportação 26.1.2 e sua mudança de índice do canvas pertencem à fase 10.

```powershell
python design/upgrade-refresh/export_upgrades.py --target 1.21.1
python tools/verify-upgrade-visuals.py --preview build/integrated-audit/phase2-visuals.png
```

O verificador confere os nove modelos, índices estáveis, quinas preservadas e primeiro/último quadro das 270 faixas. O gate do JAR confere os destinos e dimensões dos recursos empacotados. Evidências e limites estão no [registro da fase 2](../integrations/INTEGRATED_DYNAMICS_PHASE_2.md).

Correção da hotbar no NeoForge 26.1.2 (P07/P12): atualizar o atlas de texturas não invalida a imagem pronta mantida por GuiItemAtlas. LinkedUpgradeGuiAnimationMixin marca ItemStackRenderState como animado somente durante a transição e somente para LinkedModelProperty. Isso faz o cache da GUI redesenhar o canvas a cada frame; ao terminar, o ícone estático volta a ser reutilizado. A correção anterior de upload, isoladamente, não resolveu a hotbar, conforme reprodução do usuário. Validação visual desta correção permanece pendente.

## Port 26.1.2 — quinto estado

Integrated ocupa 5 e o canvas passa a 6 em linked_state. O exportador aceita --target 26.1.2 e grava definições de item range_dispatch; os quatro índices anteriores, sprites e tempos ficam preservados. tools/verify-upgrade-visuals.py --target 26.1.2 verifica os pixels e as 270 faixas, e o gate do JAR verifica definições e recursos empacotados. O 26.3 usa o mesmo formato e os mesmos recursos (`--target 26.3`), inclusive os dos backends sem versão nesse target. [Evidências](../integrations/INTEGRATED_DYNAMICS_26_1_2.md).
