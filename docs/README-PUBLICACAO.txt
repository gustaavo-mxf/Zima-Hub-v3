ZIMA HUB 3.0 — LANDING PAGE
==========================

1. TESTE LOCAL
Extraia o ZIP. Abra index.html no navegador. Para testar os ícones SVG e todos os recursos via HTTP, abra o terminal na pasta e execute:
  python -m http.server 8000
Acesse http://localhost:8000. Ctrl+C para parar.

2. PUBLICAÇÃO NO GITHUB PAGES
No repositório gustaavo-mxf/Zima-Hub, crie uma pasta docs e coloque NELA todo o conteúdo extraído (index.html, doacao.html, style.css, script.js, assets e .nojekyll). Não substitua arquivos do app Android.
Depois, com o repositório público, abra Settings > Pages > Build and deployment > Source: Deploy from a branch > main (ou sua branch principal) > /docs > Save.
O endereço esperado é https://gustaavo-mxf.github.io/Zima-Hub/.

3. APK
O APK não foi enviado junto com as imagens. Por isso, o botão leva inicialmente a GitHub Releases. Publique uma release pública com a tag v3.0 e anexe o APK. A página procura automaticamente uma release estável v3.0/v3.0.0 com arquivo .apk usando a API pública do GitHub (se indisponível, mantém o link de Releases).
Para garantir o link direto, abra script.js e preencha RELEASE.apkUrl com o URL EXATO do APK publicado, por exemplo:
  apkUrl: 'https://github.com/gustaavo-mxf/Zima-Hub/releases/download/v3.0/Zima-Hub.apk'
O exemplo só funciona se a tag e o nome do APK corresponderem à release real. Confirme a URL e teste em navegador anônimo. Não use links temporários do GitHub Actions como download público.

4. ANTES DE PUBLICAR
- Confira os nomes das opções e o fluxo do guia no APK V3.0; as instruções foram elaboradas a partir das capturas fornecidas e do contexto do projeto, sem teste direto do aplicativo.
- Confirme a chave Pix e os dados do titular no seu banco; a chave será pública na página de doação. Nenhum pagamento ocorre pelo site.
- Se desejar anunciar código aberto, torne o repositório público e inclua uma licença adequada. O texto atual informa que o código será disponibilizado publicamente.
- Verifique direitos sobre as artes de jogos e as imagens de fundo enviadas antes de publicá-las. As capturas são fornecidas pelo autor; o site não distribui ROMs.
- Verifique o APK assinado e mantenha a distribuição pelo repositório oficial. O texto não promete segurança absoluta de um binário não analisado.

5. ESTRUTURA
index.html: landing page
style.css: layout, cores e responsividade
script.js: guia interativo, menu, imagens ampliadas, link do APK, cópia Pix
doacao.html: página independente de doação
assets/: logo, capturas reais otimizadas em WebP e ícones vetoriais SVG

Site estático, sem backend, sem frameworks, sem fontes ou bibliotecas externas. Apenas a consulta opcional ao GitHub para encontrar a release usa rede.
