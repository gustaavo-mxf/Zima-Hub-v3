ZIMA HUB 3.0 — LANDING PAGE
==========================

1. TESTE LOCAL
Extraia o ZIP. Abra index.html no navegador. Para testar os ícones SVG e todos os recursos via HTTP, abra o terminal na pasta e execute:
  python -m http.server 8000
Acesse http://localhost:8000. Ctrl+C para parar.

2. PUBLICAÇÃO NO GITHUB PAGES
No repositório gustaavo-mxf/Zima-Hub, crie uma pasta docs e coloque NELA todo o conteúdo extraído (index.html, doacao.html, style.css, script.js, assets, downloads e .nojekyll). Não substitua arquivos do app Android.
Depois, com o repositório público, abra Settings > Pages > Build and deployment > Source: Deploy from a branch > main (ou sua branch principal) > /docs > Save.
O endereço esperado é https://gustaavo-mxf.github.io/Zima-Hub/.

3. APK — DOWNLOAD DIRETO
O APK fornecido pelo autor está incluído em downloads/ZimaHub-v3.apk (36,6 MB). Os botões de download usam um link HTML relativo com atributo download, sem depender de JavaScript, GitHub Releases ou API.
Mantenha a pasta downloads dentro de docs, ao lado de index.html. O arquivo excede o limite de 25 MiB do upload pelo navegador do GitHub; use GitHub Desktop ou Git via terminal para enviar o conteúdo. O arquivo está abaixo do limite de 100 MiB por arquivo do Git.
Após publicar, teste https://gustaavo-mxf.github.io/Zima-Hub/downloads/ZimaHub-v3.apk em uma janela anônima.

4. ANTES DE PUBLICAR
- Confira os nomes das opções e o fluxo do guia no APK V3.0; as instruções foram elaboradas a partir das capturas fornecidas e do contexto do projeto, sem teste direto do aplicativo.
- Confirme a chave Pix e os dados do titular no seu banco; a chave será pública na página de doação. Nenhum pagamento ocorre pelo site.
- Se desejar anunciar código aberto, torne o repositório público e inclua uma licença adequada. O texto atual informa que o código será disponibilizado publicamente.
- Verifique direitos sobre as artes de jogos e as imagens de fundo enviadas antes de publicá-las. As capturas são fornecidas pelo autor; o site não distribui ROMs.
- Verifique o APK assinado e mantenha a distribuição pelo repositório oficial. O texto não promete segurança absoluta de um binário não analisado.

5. ESTRUTURA
index.html: landing page
style.css: layout, cores e responsividade
script.js: guia interativo, menu, imagens ampliadas, cópia Pix
doacao.html: página independente de doação
assets/: logo, capturas reais otimizadas em WebP e ícones vetoriais SVG

downloads/: arquivo APK original fornecido pelo autor

Site estático, sem backend, sem frameworks, sem fontes ou bibliotecas externas.
