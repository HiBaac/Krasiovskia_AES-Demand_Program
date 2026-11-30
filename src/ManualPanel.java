import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

public class ManualPanel extends JPanel {

    private static final float ZOOM_MIN = 0.75f;
    private static final float ZOOM_MAX = 2.0f;
    private static final float BASE_SCALE = 1.3f;                    // tamanho no ecrã (zoom 100%)
    private static final float RENDER_SCALE = BASE_SCALE * ZOOM_MAX; // 2.6 ≈ 187 DPI (qualidade)
    private static final Color FUNDO = new Color(30, 30, 30);

    private final JPanel pagesPanel = new JPanel();
    private final JLabel zoomLabel = new JLabel(" 100% ");
    private final List<PageView> paginas = new ArrayList<>();
    private PDDocument doc;
    private volatile SwingWorker<Void, BufferedImage> worker;
    private float zoom = 1.0f;
    private File ficheiroAtual;                  // o PDF que está aberto agora

    public ManualPanel() {
        this("Remaster Manual.pdf");
    }

    public ManualPanel(String ficheiro) {
        this(ficheiro, "EN");
    }

    /**
     * @param ficheiro nome do PDF original (em inglês), dentro da pasta Game-Manual
     * @param idioma   código do idioma (PT, ES, DE...). Se existir "Nome_PT.pdf" abre esse; senão abre o original.
     */
    public ManualPanel(String ficheiro, String idioma) {
        setLayout(new BorderLayout());
        setBackground(FUNDO);

        pagesPanel.setLayout(new BoxLayout(pagesPanel, BoxLayout.Y_AXIS));
        pagesPanel.setBackground(FUNDO);

        JButton mais = new JButton("+");
        JButton menos = new JButton("-");
        mais.addActionListener(e -> mudarZoom(+0.25f));
        menos.addActionListener(e -> mudarZoom(-0.25f));

        JToolBar toolbar = new JToolBar();
        toolbar.setFloatable(false);
        toolbar.add(menos);
        toolbar.add(zoomLabel);
        toolbar.add(mais);

        JScrollPane scroll = new JScrollPane(pagesPanel);
        scroll.getVerticalScrollBar().setUnitIncrement(30);

        add(toolbar, BorderLayout.NORTH);
        add(scroll, BorderLayout.CENTER);

        carregar(ficheiro, idioma);
    }

    /**
     * Escolhe o PDF a abrir, por esta ordem:
     *   1. "Nome_PT.pdf"  (o idioma escolhido)
     *   2. "Nome_EN.pdf"  (o original em inglês, se tiver o sufixo _EN)
     *   3. "Nome.pdf"     (o original sem sufixo)
     * Assim funciona quer o original se chame "Remaster Manual.pdf" quer "Remaster Manual_EN.pdf".
     */
    private static File escolherFicheiro(String ficheiro, String idioma) {
        File pasta = Plataforma.recurso("Game-Manual");

        // nome sem ".pdf" e sem um "_EN" que já venha no nome
        String base = ficheiro.toLowerCase().endsWith(".pdf") ? ficheiro.substring(0, ficheiro.length() - 4) : ficheiro;
        if (base.toUpperCase().endsWith("_EN")) base = base.substring(0, base.length() - 3);

        String[] candidatos = {
                base + "_" + (idioma == null ? "EN" : idioma.toUpperCase()) + ".pdf",
                base + "_EN.pdf",
                base + ".pdf"
        };
        // procura sem ligar a maiúsculas/minúsculas (".PDF" ou ".pdf" servem os dois)
        File[] existentes = pasta.listFiles();
        for (String nome : candidatos) {
            if (existentes == null) break;
            for (File f : existentes) {
                if (f.isFile() && f.getName().equalsIgnoreCase(nome)) return f;
            }
        }
        return new File(pasta, candidatos[1]);   // nenhum existe: a mensagem de erro mostra o nome do inglês
    }

    /** Abre (ou troca) o PDF mostrado. Chamar quando o idioma da app muda. */
    public void carregar(String ficheiro, String idioma) {
        File pdf = escolherFicheiro(ficheiro, idioma);
        if (pdf.equals(ficheiroAtual)) return;          // já está aberto: não faz nada

        fechar();
        paginas.clear();
        pagesPanel.removeAll();
        pagesPanel.revalidate();
        pagesPanel.repaint();
        ficheiroAtual = pdf;

        try {
            doc = Loader.loadPDF(pdf);
            renderizar();
        } catch (Exception e) {
            mostrarErro("Não foi possível abrir o manual: " + pdf.getPath());
        }
    }

    private void mudarZoom(float delta) {
        float novo = Math.max(ZOOM_MIN, Math.min(ZOOM_MAX, zoom + delta));
        if (novo == zoom) return;
        zoom = novo;
        zoomLabel.setText(" " + Math.round(zoom * 100) + "% ");
        for (PageView p : paginas) p.setZoom(zoom);   // só redimensiona, não re-renderiza
        pagesPanel.revalidate();
        pagesPanel.repaint();
    }

    /** Renderiza todas as páginas uma só vez, em segundo plano. */
    private void renderizar() {
        final PDDocument d = doc;
        worker = new SwingWorker<Void, BufferedImage>() {
            @Override
            protected Void doInBackground() throws Exception {
                try {
                    PDFRenderer renderer = new PDFRenderer(d);
                    for (int i = 0; i < d.getNumberOfPages() && !isCancelled(); i++) {
                        publish(renderer.renderImage(i, RENDER_SCALE, ImageType.RGB));
                    }
                } finally {
                    // se entretanto se abriu outro PDF, é este worker que fecha o antigo
                    // (fechá-lo noutro sítio enquanto ainda se desenha dava erros)
                    if (isCancelled() || worker != this) fecharDocumento(d);
                }
                return null;
            }

            @Override
            protected void process(List<BufferedImage> imgs) {
                if (worker != this) return;               // páginas de um PDF que já foi trocado
                for (BufferedImage img : imgs) {
                    PageView p = new PageView(img, zoom);
                    paginas.add(p);
                    pagesPanel.add(p);
                    pagesPanel.add(Box.createVerticalStrut(10));
                }
                pagesPanel.revalidate();
                pagesPanel.repaint();
            }
        };
        worker.execute();
    }

    private void mostrarErro(String msg) {
        pagesPanel.removeAll();
        JLabel erro = new JLabel(msg);
        erro.setForeground(Color.WHITE);
        pagesPanel.add(erro);
        pagesPanel.revalidate();
        pagesPanel.repaint();
    }

    /** Chamar ao fechar a janela principal. */
    public void fechar() {
        SwingWorker<Void, BufferedImage> w = worker;
        worker = null;
        if (w != null && !w.isDone()) {
            w.cancel(false);                   // pára no fim da página atual e fecha o documento
        } else {
            fecharDocumento(doc);
        }
        doc = null;
    }

    private static void fecharDocumento(PDDocument d) {
        try {
            if (d != null) d.close();
        } catch (Exception ignored) { }
    }

    /** Uma página: guarda a imagem em alta resolução e desenha-a com suavização. */
    private static class PageView extends JComponent {
        private final BufferedImage img;

        PageView(BufferedImage img, float zoom) {
            this.img = img;
            setAlignmentX(Component.CENTER_ALIGNMENT);
            setZoom(zoom);
        }

        void setZoom(float zoom) {
            float f = zoom * BASE_SCALE / RENDER_SCALE;
            Dimension d = new Dimension(Math.round(img.getWidth() * f), Math.round(img.getHeight() * f));
            setPreferredSize(d);
            setMaximumSize(d);
            setMinimumSize(d);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2.drawImage(img, 0, 0, getWidth(), getHeight(), null);
            g2.dispose();
        }
    }
}