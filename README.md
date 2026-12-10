# Zima Hub V3

Frontend Android em português, em paisagem e tela cheia. Baseado no projeto completo V2 + atualização UI/UX. A interface adota o contraste preto/branco/ciano, linhas finas, hierarquia e tipografia limpa inspirada em Zima Blue e Tron: Uprising. Não contém ROMs, BIOS ou emuladores. Funciona offline.

## Compilar pelo GitHub (recomendado)

1. Extraia o ZIP. Envie **todo o conteúdo**, inclusive a pasta oculta `.github`, para a raiz do novo repositório. A raiz deve conter `app/`, `build.gradle`, `settings.gradle`, `tests/` e `.github/workflows/android.yml`.
2. No GitHub abra Actions → Android APK — Zima Hub V3 → Run workflow. Também compila em pushes para `main`.
3. O workflow executa os testes Java, instala Android SDK 35 e Build Tools 35.0.0, usa Java 17 e Gradle 8.9, gera o APK e verifica sua assinatura.
4. Em uma execução bem-sucedida, baixe o artefato `ZimaHub-v3-apk-debug` e extraia `ZimaHub-v3.apk`.

O parâmetro `audio_atrac` padrão é verdadeiro (mantém a dependência de áudio V2). Desmarque-o para uma compilação leve, sem FFmpegKit. O áudio de apresentação pode não tocar nessa variante, mas a biblioteca continua funcionando.

**Instalação:** a V3 mantém o applicationId `com.zimahub.launcher`, namespace da V2, com versionCode 3. Para atualizar sem perder personalização, o APK precisa ser assinado pela mesma chave da versão instalada. O debug de outro repositório pode ter outra assinatura. Não desinstale a V2 sem preservar os arquivos/personalizações de interesse. Saves/ROMs dos emuladores não são gerenciados pelo Zima. O projeto não inclui chaves privadas.

### Compilar localmente

Android Studio, JDK 17, SDK Platform 35 e Build-Tools 35.0.0. Abra a pasta extraída e sincronize o Gradle. Use Build → Generate APK(s), ou `gradle :app:assembleDebug` com Gradle 8.9. `GERAR_APK.bat` copia o resultado para `saida/ZimaHub.apk`. `GERAR_APK_LEVE.bat` usa as ferramentas locais do SDK e não inclui FFmpegKit. A primeira compilação Gradle precisa de conexão.

## Biblioteca: três modos

| Modo | Consoles | Jogos | A | X |
|---|---|---|---|---|
| 01 / XMB clássico | ← → | ↑ ↓ | Jogar | Detalhes |
| 02 / Coverflow | ↑ ↓ | ← → | Jogar | Detalhes |
| 03 / Cinematic | ← → | ↑ ↓ | Jogar | Detalhes |

L1/R1 alternam consoles nos três modos. Start ou engrenagem abrem Configurações. B volta dos detalhes/configurações. Também aceita analógicos e toque: deslize na direção indicada; no XMB e Coverflow, toque uma vez para selecionar, novamente para jogar, ou mantenha pressionado para detalhes. No Cinematic, toque diretamente Jogar ou Detalhes. Use setas da plataforma ou gesto horizontal para alternar console.

- XMB preserva a estrutura da V2 e seu wallpaper fixo. O ícone e o título selecionado podem ser personalizados.
- Coverflow tem capas 2:3, perspectiva por `Camera`/`Matrix`, escala, transparência, gradiente lateral e animações baseadas na posição real de rolagem. Mostra até cinco capas próximas. A plataforma ativa tem indicador ciano; as demais aparecem atenuadas.
- Cinematic usa o banner do jogo em tela cheia, menu Jogar/Detalhes, contraste com degradês, título tipográfico ou imagem. O próximo painel entra por rolagem vertical com encaixe animado. Quando não há banner, usa o wallpaper. O cabeçalho e a barra de navegação permanecem fixos.
- As trocas de plataforma utilizam fade e interpolação da posição da barra de plataformas. Os controles continuam funcionando sem dependência de rede.

## Configurações internas

A engrenagem abre uma tela própria, não uma lista de diálogo Android. Abas Geral, Interface, Emuladores e Jogos. Fundos escuros, linhas ciano discretas, foco de controle e textos de ajuda. Os seletores de arquivos e teclado ainda são os componentes do sistema Android para respeitar permissões e acessibilidade.

- **Geral:** pastas de ROMs, atualizar biblioteca, cadastrar, editar (perfis adicionais) e excluir emuladores, sons, áudio de apresentação, edição PPSSPP quando presente e sair.
- **Interface:** três layouts, aviso de proporção do Coverflow, wallpaper, restauração de wallpaper, contraste e tamanho dos ícones.
- **Emuladores:** importar/restaurar ícones das plataformas cadastradas; a lista acompanha o cadastro e a exclusão.
- **Jogos:** configurações visuais e ícones dos jogos; importar ou restaurar banner, capa vertical, imagem do título e miniatura XMB. Também acessível em Detalhes → Personalizar imagem.

### Imagens

| Tipo | Sugestão de imagem | Comportamento padrão |
|---|---|---|
| Wallpaper | 2408 × 1080, paisagem | Wallpaper da V2 |
| Banner | 2408 × 1080 ou equivalente, paisagem | PIC1.PNG PSP; opening.bnr GameCube; wallpaper se não disponível |
| Capa vertical | 600 × 900 (2:3) | Miniatura da ROM ou miniatura XMB personalizada, recortada para preencher |
| Título | PNG transparente, preferencialmente panorâmico | Nome do jogo com fonte padronizada |
| Miniatura XMB | imagem horizontal | ICON0.PNG PSP ou banner GameCube |
| Ícone de console | PNG transparente, 256 × 256 | Ícone V2 PSP/Dolphin; ícone do app para cadastros novos |

O Coverflow pode cortar imagens horizontais para preencher a capa, mas não estica a proporção. O aviso informa essa limitação. A imagem de título tem prioridade sobre o texto quando presente. Use títulos brancos/claro sobre fundos escuros; o Zima aplica degradês para contraste. PNG mantém transparência para logos, capas, banners e ícones. As imagens são copiadas, reduzidas e mantidas nos dados privados do aplicativo; não alteram a galeria ou a ROM. Não é necessário manter o arquivo original selecionado. A restauração apaga somente a cópia do Zima. Não há scraper externo nesta versão.

## Cadastrar emulador

1. Instale e configure o emulador separadamente.
2. Crie uma subpasta de jogos (por exemplo `Download/ROMs/PS1`), com pelo menos uma ROM que corresponda às extensões.
3. Zima → Configurações → Geral → Cadastrar emulador. Escolha um app instalado com perfil conhecido, nome da plataforma, pasta e ícone opcional. As extensões são definidas pelo perfil.
4. O Zima detecta automaticamente perfis conhecidos, preenche as extensões e verifica se o aplicativo instalado expõe uma atividade de abertura compatível, usando uma ROM encontrada na pasta. Não inicia a ROM durante o cadastro. Sem método compatível, não salva o cadastro. A validação de atividade exportada não garante que a implementação interna do emulador realmente execute a ROM; isso só pode ser confirmado em Android real.
5. Salve e a plataforma entra na biblioteca. Em Geral, altere a pasta, edite perfis adicionais ou exclua qualquer cadastro, inclusive PSP e Dolphin. A exclusão não desinstala emuladores nem remove ROMs, saves ou artes dos jogos. Se excluir todos, a biblioteca apresenta uma opção para voltar a Geral e cadastrar novamente.

| Perfil | Método |
|---|---|
| PPSSPP / Gold / Legacy | ACTION_VIEW, URI, atividade PpssppActivity e Args |
| Dolphin oficial | AutoStartFile, atividade da V2 |
| DuckStation | bootPath, resumeState false |
| AetherSX2 / NetherSX2 | bootPath, EmulationActivity (inclui IDs Turnip conhecidos) |
| Redream | ACTION_VIEW, URI, MainActivity |
| Flycast | ACTION_VIEW, URI, MainActivity |
| Cadastros genéricos antigos | Mantidos para preservar dados; novos cadastros exigem perfil conhecido |

Em instalações novas, PSP (PPSSPP) e Dolphin (GameCube/Wii) são pré-cadastrados, mas não instalados. Ambos podem ser excluídos; a exclusão é persistida. O limite é de 64 plataformas ativas e novos cadastros bloqueiam nome ou pacote duplicado, incluindo variantes PPSSPP. O scanner valida extensão e, para PSP/Dolphin, verifica a estrutura interna de ISOs e formatos suportados; rejeita a seleção de uma pasta sem jogos compatíveis. Alguns contêineres comprimidos são identificados somente pela assinatura, sem decodificar todo o conteúdo. A validação não garante que um jogo execute. O Android não permite acesso universal a Android/data, Android/obb ou raiz de Downloads pelo SAF; selecione subpastas. Algumas ROMs dependem de arquivos irmãos, BIOS ou permissões configuradas dentro do emulador. O Zima não copia ROMs para contornar essas restrições. ScummVM, Vita3K e RetroArch não estão no catálogo de integração porque dependem de IDs, bibliotecas internas ou seleção de core; não são tratados como se bastasse escolher uma pasta. Forks e mudanças de versão podem exigir perfis diferentes. Não há promessa de compatibilidade universal. A abertura é feita por Intent Android, não por shell.

## Implementação e desempenho

`MainActivity.java`: interface Canvas original e novas visualizações, animações, configurações, armazenamento de arte, scanner SAF e inicialização. `EmulatorProfiles.java`: catálogo de compatibilidade e normalização de extensões. `RomArt.java`: extrator V2 mantido, com limites para leitura de blocos. Preferências e cadastros persistidos localmente. Não há serviço de fundo permanente, gamificação, conta online ou telemetria. O carregamento de imagens e a busca de arquivos são assíncronos; a pintura utiliza apenas jogos próximos à seleção. O cache LRU de artes é limitado por bytes; wallpaper e ícones são reduzidos na importação. Animações e áudio de apresentação são interrompidos ao perder o primeiro plano. O usuário pode manter o XMB para economizar memória em aparelhos com menos RAM.

O extrator suporta PSP ISO, CSO v1, PBP e GameCube GCM/ISO, GCZ. RVZ, Wii, CHD e ZSO podem ser listados quando passam a validação do perfil, porém não têm extração garantida. CSO v2 não é aceito pelo leitor de validação atual; use ISO ou CSO v1 para esses casos. Jogos de outras plataformas usam arte manual e wallpaper. As imagens de PSP são ICON0/PIC1; o banner de GameCube é 96 × 32, logo não substitui uma arte panorâmica de alta resolução. O áudio de apresentação continua opcional em Detalhes. A biblioteca FFmpegKit é carregada por reflexão; pode falhar caso a ROM não tenha áudio ou o codec não esteja disponível.

## Estado da entrega e testes

Atualização modular V3. Foi feita análise sintática do Java e compilação/execução de 28 verificações do núcleo Java puro, incluindo extração de arte, validação cruzada de ROMs e perfis. `tests/run-tests.sh` reproduz os testes com JDK 17+; resultados em `tests/RESULTADOS.txt`. XML de manifesto e recursos analisados. Nenhuma ROM comercial foi usada nos testes.

**Não foi possível gerar ou executar o APK neste ambiente**: não há SDK Android, Gradle, D8, apksigner ou dispositivo/emulador Android, e o download do SDK falhou por DNS/rede. A validação sintática não substitui compilação com as APIs do Android. O workflow de CI foi incluído para compilar e validar assinatura. Compatibilidade real por versão do emulador, desempenho no Galaxy A14, perspectiva visual, fontes e navegação física não foram medidos aqui. Não há APK binário dentro do ZIP.

## Referências

- Android SAF: https://developer.android.com/training/data-storage/shared/documents-files
- Intents e permissões: https://developer.android.com/training/package-visibility/use-cases
- Perfis externos: https://github.com/TapiocaFox/Daijishou/wiki/Start-Arguments
- Pegasus: https://pegasus-frontend.org/docs/user-guide/platform-android/
- PPSSPP: https://www.ppsspp.org/docs/reference/front-end-integration/
- FFmpegKit opcional LGPL: https://central.sonatype.com/artifact/dev.ffmpegkit-maintained/ffmpeg-kit-min/8.1.7 ; https://github.com/ffmpegkit-maintained/ffmpeg
