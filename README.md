# Carrinho Certo 🛒

Aplicativo Android de lista e carrinho de supermercado: escaneia o código de
barras, lê o preço da etiqueta pela foto, soma o carrinho em tempo real,
compara com os preços que você já pagou em outros mercados e confere o cupom
fiscal no fechamento — apontando divergência entre a gôndola e o caixa.

## Como baixar e instalar o APK

1. Abra a página de **Releases** deste repositório:
   <https://github.com/josefreirebsb-prog/carrinho-certo-app/releases>
2. Baixe o arquivo **`carrinho-certo-0.7.0.apk`** da versão mais recente.
3. Abra o arquivo no celular Android. Quando o sistema perguntar, permita
   **instalar aplicativos de fontes desconhecidas** (é o aviso normal para
   APK instalado fora da Play Store).
4. Toque em **Instalar** e depois em **Abrir**.

Para atualizar depois, é só baixar o APK novo da Release mais recente e
instalar por cima — seus dados continuam no aparelho. Dentro do app, em
**Ajustes → Verificar atualização**, ele avisa se há versão nova.

## O que o app faz

- **Carrinho**: estabelecimento, orçamento opcional com alerta (80% e 100%),
  leitura de código de barras com nome do produto buscado pelo código (se não
  achar, você digita uma vez e ele guarda), fluxo contínuo
  escanear → preço → próximo, total sempre visível.
- **Preço**: digitado ou lido da foto da etiqueta, sempre com confirmação
  manual. O app guarda a **origem do preço** (digitado ou etiqueta).
- **Unidades**: un, g, kg, ml e l, com o selo da unidade ao lado da
  quantidade e a conta mostrada na tela (preço do kg × peso, gramas ÷ 1000,
  preço do litro × volume, ml ÷ 1000, unidade × quantidade).
- **Comparar**: menor e último preço já pagos daquele produto em cada
  mercado, usando só o seu histórico, com data e diferença para o preço atual.
- **Lista**: montar e marcar itens, importar colando texto de qualquer lugar
  (Keep, WhatsApp, bloco de notas, e-mail — um item por linha, em ordem
  alfabética, sem duplicar) e compartilhar por WhatsApp, e-mail ou outros
  aplicativos.
- **Finalizar**: forma de pagamento (dinheiro, Pix, crédito, débito ou cartão
  Flash) e, antes de fechar, opção de fotografar o cupom/nota para conferir.
  Se houver divergência, o app mostra se foi **digitação errada** ou
  **etiqueta cobrada diferente no caixa**. O **preço do caixa é o correto**:
  os itens são corrigidos pelo cupom e marcados como "corrigido pelo cupom".
  Dá para pular a conferência.
- **Histórico e Preços**: compras com pagamento e divergências, menor/último
  preço por produto e a estatística de **divergência gôndola × caixa** por
  estabelecimento e por produto. Só item com preço lido da etiqueta conta
  contra o mercado; erro de digitação fica separado.
- **Ajustes**: tamanho do texto de 85% a 140%, salvo no aparelho, e
  verificação de atualização.

## Privacidade

- **Dados só no aparelho**: carrinho, lista, histórico e preços ficam no
  armazenamento local do celular. Nada é enviado para servidor nenhum.
- **Nenhuma chave de API**: a leitura de código de barras e a leitura de
  texto da etiqueta e do cupom (OCR) rodam **no próprio aparelho**, com o
  ML Kit do Google Play Services. Não há chave embutida no código nem no APK.
- **Internet só para duas coisas**: buscar o nome do produto pelo código de
  barras (Open Food Facts, banco de dados aberto) e verificar se há versão
  nova nas Releases do GitHub. Sem internet, o app funciona normalmente —
  só o nome do produto precisa ser digitado.
- **Foto do cupom**: a imagem é usada só para a leitura no momento da
  conferência e **não fica guardada** no app (para não pesar no aparelho);
  o que fica salvo é o resultado da conferência e as divergências.

## Para desenvolvedores

- App nativo mínimo em Java (uma Activity com WebView) carregando o app local
  em `app/src/main/assets/index.html` (HTML/CSS/JS embutidos, sem CDN,
  funciona offline). Ponte JS para código de barras, OCR, compartilhamento e
  abertura de links.
- Dependências: ML Kit Code Scanner
  (`play-services-code-scanner`) e ML Kit Text Recognition
  (`play-services-mlkit-text-recognition`), mais `androidx.core` para o
  FileProvider da foto. compileSdk/targetSdk 34, minSdk 26, JDK 17.
- O APK é compilado pelo GitHub Actions
  (`.github/workflows/build-apk.yml`) a cada push na `main`: gera o
  `assembleDebug`, publica como artifact da execução e anexa na Release
  `v0.7.0`.
- Nenhum segredo no repositório: sem chaves de API, sem keystore, sem
  `local.properties` (veja o `.gitignore`).
