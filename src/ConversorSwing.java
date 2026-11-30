import java.awt.*;
import java.util.*;
import java.util.prefs.Preferences;
import javax.swing.*;
import javax.swing.text.*;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicComboPopup;
import javax.swing.plaf.basic.ComboPopup;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

public class ConversorSwing extends JFrame {

    private static final String TITULO = "Unifild - Krasylovskya AES-Interactive Manual";
    private static final String VERSAO = "";          // sem número no ecrã de carregamento (a 6.x ainda não é oficial)

    private final Preferences prefs = Preferences.userRoot().node("ConversorSwing");

    // Textos da interface: vêm da base de dados (tabela Traducao: um texto por idioma e por chave).
    // O português fica também aqui, como reserva: se a base de dados faltar, ou faltar algum texto,
    // a app mostra-o em português em vez de ficar sem nada.
    private static final Map<String, String> PT_RESERVA = new HashMap<>();
    private static final Map<Idioma, Map<String, String>> TRAD = new HashMap<>();   // idiomas já lidos da BD

    static {
        // PORTUGUÊS
    Map<String, String> pt = PT_RESERVA;
    pt.put("title", "Conversor MWe → MWt");
    pt.put("lang", "Idioma:");
    pt.put("demand", "Demanda (MWe):");
    pt.put("adjust", "Ajustes (MWe):");
    pt.put("calculate", "Calcular");
    pt.put("reactor", "Reator: ");
    pt.put("turbine5", "Turbina 5:");
    pt.put("turbine6", "Turbina 6:");
    pt.put("inlet", "Válvula Inlet:");
    pt.put("tips", "Instruções");
    pt.put("tabConverter", "Conversor");
    pt.put("tabManual", "Manual do Jogo");
    pt.put("tabEmergency", "Operações de Emergência");
    pt.put("tabRefuel", "Manual de Reabastecimento");
    pt.put("menuSim", "Simulador");
    pt.put("simPower", "Alimentação");
    pt.put("simGrid", "Rede");
    pt.put("simAuto", "Automático");
    pt.put("simReset", "Repor");
    pt.put("simInstant", "Instantâneo");
    pt.put("simTtGridOn", "A rede de 20 kV está ligada e alimenta o Unit Transformer e os transformadores PWA-3/PWB-3. Clica para cortar a rede (as turbinas sincronizadas disparam).");
    pt.put("simTtGridOff", "A rede está desligada. Clica para ligar a rede de 20 kV.");
    pt.put("simTtStopped", "{0}: parada. Clica para arrancar.");
    pt.put("simTtStarting", "{0}: a arrancar, faltam {1}. Clica para disparar.");
    pt.put("simTtRunning", "{0}: à velocidade nominal. Clica para disparar.");
    pt.put("simTtCoast", "{0}: a abrandar por inércia. Clica para arrancar outra vez.");
    pt.put("simTtSynced", "{0}: sincronizada com a rede, o Main Bus pode conduzir. Clica para dessincronizar.");
    pt.put("simTtSyncReady", "{0}: pronta. Clica para sincronizar com a rede.");
    pt.put("simTtSyncNotReady", "{0}: tem de estar a 3000 rpm para sincronizar.");
    pt.put("simTtSyncNoGrid", "{0}: para sincronizar é preciso a rede ligada e o Main Bus fechado.");
    pt.put("simTtInstOn", "Arranque instantâneo ligado: a TG-5/TG-6 fica logo a 3000 rpm ao arrancar. Clica para desligar.");
    pt.put("simTtInstOff", "Arranque instantâneo desligado: a TG-5/TG-6 demora ~30 s a chegar às 3000 rpm. Clica para ligar.");
    pt.put("simTtReset", "Volta tudo ao estado inicial: disjuntores, rede, turbinas e diesel.");
    pt.put("simStarting", "a arrancar");
    pt.put("simCoast", "a abrandar");
    pt.put("simConflict", "Conflito de relés: fontes fora de sincronismo! A proteção abriu");
    pt.put("simConflictTrip", "A {0} disparou");
    pt.put("simSyncLost", "Rede perdida: sincronismo quebrado, disparo da");
    pt.put("simSynced", "sincronizada");
    pt.put("simNotSynced", "não sincronizada");
    pt.put("simMainOpen", "Main Bus aberto com a turbina sincronizada: disparo da");
    pt.put("simSyncNoGrid", "Sem rede no Main Bus: não dá para sincronizar a");
    pt.put("simTurb", "Turbogerador");
    pt.put("simTurbTxt", "Arranque da TG-5 (como no jogo): os separadores (БС) devem estar a ~7 MPa, com o alívio automático de pressão ligado. Abre 1 Isolation Valve e vai abrindo a Steam Inlet sem passar dos 250 α: com 1 válvula as 3000 rpm ficam a ~30 % (com as 2 é metade, ~15 %). Fecha o Exciter Relay e sobe a excitação até ~20 kV, a tensão da rede. Select TG-5 + Select Synchroscope e sincroniza com o ponteiro na zona verde. Depois abre a 2.ª válvula e mais vapor para dar MW; é normal a pressão dos separadores cair um pouco.");
    pt.put("simTrAcc", "Disparo: aceleração excessiva (> 250 α)");
    pt.put("simTrOver", "Disparo: sobrevelocidade (> 3300 rpm)");
    pt.put("simTrSync", "Disparo: sincronização fora de fase ou com tensão diferente da rede");
    pt.put("simTrLoF", "Disparo: perda de excitação (Loss Of Field)");
    pt.put("simTrManual", "Disparo de emergência da turbina");
    pt.put("simTrReset", "A turbina está disparada: carrega em %s primeiro");
    pt.put("simTurbSelect", "Primeiro carrega em Select TG-5 e Select Synchroscope");
    pt.put("simTurbSlow", "A turbina ainda não chegou às 3000 rpm");
    pt.put("simTurbSynced", "TG-5 sincronizada com a rede: abre mais vapor para dar potência");
    pt.put("simTurbDesynced", "TG-5 fora da rede: o vapor vai fechando e a turbina abranda devagar");
    pt.put("simTurbStopped", "A turbina parou: já podes arrancá-la outra vez");
    pt.put("simTurbHint", "Clica nos comandos da consola. Nos manípulos, o lado esquerdo baixa e o direito sobe (mantém carregado).");
    pt.put("simFull", "Ecrã inteiro");
    pt.put("simFullExit", "Sair do ecrã inteiro (Esc)");
    pt.put("simHelp", "Como funciona");
    pt.put("tbG1", "Análise");
    pt.put("tbG2", "Aritmética");
    pt.put("tbG3", "Arredondamentos");
    pt.put("tbG4", "Probabilidades");
    pt.put("tbG5", "Log, raízes e hiperbólicas");
    pt.put("tbInt", "Integral");
    pt.put("tbUseFunc", "Usar uma função já escrita?");
    pt.put("tbOpenTools", "Não, abrir as ferramentas");
    pt.put("tbSum", "Somatório");
    pt.put("tbProd", "Produtório");
    pt.put("tbDer", "Derivada");
    pt.put("tbGcd", "m.d.c.");
    pt.put("tbLcm", "m.m.c.");
    pt.put("tbFactor", "Fatores primos");
    pt.put("tbRem", "Resto");
    pt.put("tbQuo", "Quociente");
    pt.put("tbFloor", "Arred. para baixo");
    pt.put("tbCeil", "Arred. para cima");
    pt.put("tbRound", "Arredondar");
    pt.put("tbFrac", "Parte decimal");
    pt.put("tbBinom", "Combinações");
    pt.put("tbPerm", "Arranjos");
    pt.put("tbRand", "Nº aleatório");
    pt.put("tbRandint", "Inteiro aleatório");
    pt.put("tbLogA", "Log de base a");
    pt.put("tbRoot", "Raiz de índice n");
    pt.put("tbSinh", "Seno hiperb.");
    pt.put("tbCosh", "Cosseno hiperb.");
    pt.put("tbTanh", "Tangente hiperb.");
    pt.put("tbAsinh", "Arg. seno hiperb.");
    pt.put("tbAcosh", "Arg. cosseno hiperb.");
    pt.put("tbAtanh", "Arg. tangente hiperb.");
    pt.put("simPowerTxt", "Alimentação da Unidade 3. Clica nos manípulos para abrir ou fechar os disjuntores. As turbinas e os diesel arrancam (TG ~30 s, DG ~15 s) e, ao disparar, abrandam por inércia. Se a rede cair, as turbinas perdem o sincronismo e disparam. Juntar fontes fora de sincronismo faz disparar a proteção.");
    pt.put("simBasic", "Relé simples");
    pt.put("simLatch", "Auto-retenção");
    pt.put("simLogic", "Lógica E / OU");
    pt.put("simProt", "Proteção");
    pt.put("simBasicTxt", "Liga o S1: a bobina K1 fica ativa e muda os contactos. O NA (normalmente aberto) fecha e acende L1; o NF (normalmente fechado) abre e apaga L2.");
    pt.put("simLatchTxt", "Mantém carregado o START: K1 liga e o seu próprio contacto mantém-no ligado quando largas o botão. Só o STOP o desliga. É assim que se arrancam bombas e turbinas.");
    pt.put("simLogicTxt", "Dois contactos em série só deixam passar corrente se A E B estiverem ligados. Em paralelo basta A OU B. É assim que se fazem os encravamentos de segurança.");
    pt.put("simProtTxt", "Liga o motor com S1 e sobe a corrente. Acima de 100 % o relé de proteção F dispara e desliga o motor. Só volta com RESET, depois de a corrente baixar.");
    pt.put("menuSettings", "Configurações");
    // glossário (ligado ao site)
    pt.put("menuGloss", "Glossário");
    pt.put("glossSearch", "Procurar sigla ou significado");
    pt.put("glossAll", "Todas");
    pt.put("glossRefresh", "Atualizar");
    pt.put("glossRefreshTip", "Vai buscar ao site a versão mais recente do glossário");
    pt.put("glossLoading", "A atualizar a partir do site…");
    pt.put("glossUpdated", "Atualizado a {0}");
    pt.put("glossOffline", "Sem ligação: a mostrar a cópia guardada a {0}");
    pt.put("glossNever", "Ainda sem a versão do site: a mostrar as siglas do manual");
    pt.put("glossNeverOffline", "Sem ligação: a mostrar as siglas do manual até a app conseguir ligar-se ao site");
    pt.put("glossCount", "{0} siglas");
    pt.put("glossEmpty", "Nenhuma sigla encontrada.");
    pt.put("glossSite", "Para sugerir siglas novas ou correções vai a unifild.web.app › Glossário.");
    // atualização automática
    pt.put("updTitle", "Atualização disponível");
    pt.put("updText", "Já está disponível a versão {0} do Unifild (tens a {1}).");
    pt.put("updMandatory", "Esta atualização é obrigatória.");
    pt.put("updNow", "Atualizar agora");
    pt.put("updLater", "Mais tarde");
    pt.put("updExit", "Fechar a app");
    pt.put("updDownloading", "A descarregar… {0}%");
    pt.put("updDownloadingNoSize", "A descarregar…");
    pt.put("updInstalling", "A abrir o instalador…");
    pt.put("updError", "Não foi possível atualizar: {0}");
    pt.put("theme", "Tema:");
    pt.put("themeDark", "Escuro");
    pt.put("themeLight", "Claro");
    pt.put("themeGalaxy", "Galáxia");
    pt.put("themeCustom", "Personalizado");
    pt.put("chooseTheme", "Escolhe o teu tema");
    pt.put("customBg", "Cor de fundo:");
    pt.put("customAccent", "Cor de destaque:");
    pt.put("customText", "Cor do texto:");
    pt.put("customImage", "Imagem de fundo:");
    pt.put("chooseImage", "Escolher imagem…");
    pt.put("removeImage", "Remover");
    pt.put("font", "Tipo de letra:");
    pt.put("fontSize", "Tamanho:");
    pt.put("sizeSmall", "Pequeno");
    pt.put("sizeMedium", "Médio");
    pt.put("sizeLarge", "Grande");
    pt.put("menu", "Menu");
    pt.put("tipsText", """
💡 Instruções de uso:

• Demanda: entre 406 e 1000 MWe
• Ajustes: opcional; aceita negativos e decimais (ex.: -2,5)
• O reator não pode passar de 3200 MWt
• Decimais com vírgula ou ponto (até 3 casas)
""");
    pt.put("errRange", "Erro: Introduza um valor entre 406 e 1000.");
    pt.put("errReactorMax", "Erro: O reator não pode passar de %d MWt. Reduz o ajuste.");
    pt.put("errNotFound", "Erro: Valor não encontrado na base de dados.");
    pt.put("errGeneric", "Erro: ");
    pt.put("tabHistory", "Histórico");
    pt.put("tabCalcApp", "Calculadora");
    pt.put("apps", "Aplicações");
    pt.put("appCalc", "Cálculo");
    pt.put("appFunc", "Funções");
    pt.put("appEq", "Equações");
    pt.put("appTab", "Tabela periódica");
    pt.put("appBase", "Bases numéricas");
    pt.put("appXenon", "Xénon");
    pt.put("xeBefore", "Potência antes (MWt)");
    pt.put("xeAfter", "Potência depois (MWt)");
    pt.put("xeHours", "Horas desde a mudança");
    pt.put("xeNow", "Xénon agora");
    pt.put("xePeak", "Pico");
    pt.put("xeNoPeak", "sem pico (a potência subiu)");
    pt.put("xeEquil", "Novo equilíbrio");
    pt.put("xeNowMark", "agora");
    pt.put("xeHint", "Iodo-135 e xénon-135 num RBMK-1000 (valores reais). 100 % = xénon normal a 3200 MWt.");
    pt.put("xeInvalid", "Valores inválidos: potência de 0 a 3200 MWt e horas de 0 a 72.");
    pt.put("baseNumber", "Número");
    pt.put("baseLogic", "Operações lógicas com B");
    pt.put("baseInvalid", "Número inválido nesta base");
    pt.put("baseHint", "Escolhe a base e escreve o número · as outras bases atualizam sozinhas");
    pt.put("calcHint", "Escreve uma conta e carrega Enter · ↑↓ reutiliza contas anteriores · Esc volta");
    pt.put("calcClear", "Limpar");
    pt.put("calcHistory", "Histórico");
    pt.put("calcHistTitle", "Cálculos guardados");
    pt.put("calcHistUse", "Usar");
    pt.put("calcHistSearch", "Procurar");
    pt.put("calcHistSize", "Este histórico: {0} ({1} registos)  ·  Todos os históricos: {2}  ·  Base de dados: {3}");
    pt.put("calcHistClearAll", "Apagar todos os históricos");
    pt.put("calcHistClearAllMsg", "Isto apaga os históricos de todas as aplicações da calculadora: Cálculo, Funções, Equações e Xénon. Não dá para desfazer. Queres continuar?");
    pt.put("calcHistClearAllOk", "Apagar tudo");
    pt.put("calcSyntax", "Erro de sintaxe");
    pt.put("calcMath", "Erro matemático");
    pt.put("funcHint", "← → seguem a curva · ↑ ↓ trocam de curva · Shift+setas movem · + − zoom · Enter: ir para x · Esc volta");
    pt.put("funcZero", "Zero");
    pt.put("funcMin", "Mínimo");
    pt.put("funcMax", "Máximo");
    pt.put("funcInter", "Interseção");
    pt.put("funcNone", "Nada encontrado nesta parte do gráfico");
    pt.put("calcKeyboard", "Teclado");
    pt.put("funcGraph", "Gráfico");
    pt.put("funcTable", "Tabela");
    pt.put("funcExpr", "Expressões");
    pt.put("funcAdd", "Função");
    pt.put("funcNeedTwo", "É preciso pelo menos duas funções");
    pt.put("funcTableHint", "Escreve um x na última linha e carrega Enter · Delete apaga a linha · Esc volta");
    pt.put("eqHint", "Uma equação por linha, até 3 · Ex.: x^2-5x+6=0, ou 2x+y=7 com x-y=-1 · Enter resolve");
    pt.put("eqSolve", "Resolver");
    pt.put("eqNoReal", "Sem soluções reais");
    pt.put("eqInfinite", "Infinitas soluções");
    pt.put("eqNone", "Sem solução");
    pt.put("eqOnlyLinear", "Com várias incógnitas, só sistemas lineares");
    pt.put("eqNumeric", "Soluções aproximadas entre −100 e 100");
    pt.put("tabHint", "Clica num elemento ou usa as setas · Esc volta");
    pt.put("tabMass", "Massa atómica");
    pt.put("tabConfig", "Configuração eletrónica");
    pt.put("tabGroup", "Grupo");
    pt.put("tabPeriod", "Período");
    pt.put("cat0", "Metais alcalinos");
    pt.put("cat1", "Metais alcalinoterrosos");
    pt.put("cat2", "Metais de transição");
    pt.put("cat3", "Outros metais");
    pt.put("cat4", "Semimetais");
    pt.put("cat5", "Não metais");
    pt.put("cat6", "Halogéneos");
    pt.put("cat7", "Gases nobres");
    pt.put("cat8", "Lantanídeos");
    pt.put("cat9", "Actinídeos");
    pt.put("cat10", "Propriedades desconhecidas");
    pt.put("histDate", "Data");
    pt.put("histClear", "Limpar histórico");
    pt.put("histDeleteRow", "Apagar selecionado");
    pt.put("histConfirm", "Apagar todo o histórico? Esta ação não pode ser desfeita.");
    pt.put("histEmpty", "Ainda não há cálculos guardados.");
    pt.put("histCurve", "Curva da app");
    pt.put("histCalcs", "Os teus cálculos");
    pt.put("histWithAdj", "Com ajuste");
    pt.put("histDelete", "Apagar");
    pt.put("cancel", "Cancelar");
    }

    // textos de um idioma: lidos da base de dados uma vez e guardados em memória
    private static Map<String, String> trad(Idioma idioma) {
        return TRAD.computeIfAbsent(idioma, i -> {
            Map<String, String> m = new HashMap<>(PT_RESERVA);
            m.putAll(Database.getTraducoes(i.name()));
            return m;
        });
    }
    // ===================== TEMAS =====================
    private static final class Tema {
        final Color fundo, cartao, cartaoBorda, campo, campoBorda, texto,
                botao, botaoTexto, menuFundo, menuSel, reator, turbina, inlet;
        final int decoracao;              // 0 = nenhuma, 1 = estrelas, 2 = granulado, 3 = imagem

        Tema(Color fundo, Color cartao, Color cartaoBorda, Color campo, Color campoBorda, Color texto,
             Color botao, Color botaoTexto, Color menuFundo, Color menuSel,
             Color reator, Color turbina, Color inlet, int decoracao) {
            this.fundo = fundo; this.cartao = cartao; this.cartaoBorda = cartaoBorda;
            this.campo = campo; this.campoBorda = campoBorda; this.texto = texto;
            this.botao = botao; this.botaoTexto = botaoTexto;
            this.menuFundo = menuFundo; this.menuSel = menuSel;
            this.reator = reator; this.turbina = turbina; this.inlet = inlet;
            this.decoracao = decoracao;
        }
    }

    private static final int SEM_DECORACAO = 0, ESTRELAS = 1, GRANULADO = 2, IMAGEM = 3;

    // as cores de sempre
    private static final Tema ESCURO = new Tema(
            new Color(30, 30, 30), new Color(38, 38, 38), new Color(70, 70, 70),
            new Color(45, 45, 45), new Color(80, 80, 80), Color.WHITE,
            new Color(0, 120, 255), Color.WHITE,
            new Color(22, 22, 22), new Color(0, 120, 255),
            new Color(0, 255, 140), new Color(0, 170, 255), new Color(255, 200, 0), SEM_DECORACAO);

    // versão clara (cores mais escuras nos resultados para se lerem bem no branco)
    private static final Tema CLARO = new Tema(
            new Color(243, 244, 246), Color.WHITE, new Color(205, 210, 218),
            Color.WHITE, new Color(170, 176, 186), new Color(31, 35, 40),
            new Color(0, 103, 214), Color.WHITE,
            new Color(228, 231, 236), new Color(0, 103, 214),
            new Color(10, 143, 78), new Color(0, 103, 197), new Color(176, 120, 0), SEM_DECORACAO);

    // rosa pastel com granulado
    private static final Tema CANDY = new Tema(
            new Color(255, 236, 245), new Color(255, 250, 253), new Color(246, 182, 212),
            Color.WHITE, new Color(238, 160, 198), new Color(92, 34, 74),
            new Color(236, 72, 153), Color.WHITE,
            new Color(255, 214, 233), new Color(236, 72, 153),
            new Color(147, 51, 234), new Color(8, 145, 178), new Color(234, 88, 12), GRANULADO);

    // roxo escuro com estrelas e nebulosas
    private static final Tema GALAXY = new Tema(
            new Color(13, 10, 33), new Color(27, 21, 60), new Color(98, 76, 190),
            new Color(26, 20, 58), new Color(106, 86, 200), new Color(236, 232, 255),
            new Color(139, 92, 246), Color.WHITE,
            new Color(8, 6, 22), new Color(139, 92, 246),
            new Color(45, 226, 190), new Color(125, 170, 255), new Color(255, 200, 90), ESTRELAS);

    // o tema do VS Code: Solarized Dark (cores oficiais da paleta Solarized)
    private static final Tema SOLARIZED = new Tema(
            new Color(0, 43, 54), new Color(7, 54, 66), new Color(25, 85, 95),
            new Color(0, 56, 71), new Color(42, 161, 152), new Color(147, 161, 161),
            new Color(26, 113, 112), new Color(253, 246, 227),
            new Color(0, 33, 43), new Color(0, 90, 111),
            new Color(133, 153, 0), new Color(38, 139, 210), new Color(181, 137, 0), SEM_DECORACAO);

    private static final String[] TEMAS = {"ESCURO", "CLARO", "CANDY", "GALAXY", "SOLARIZED", "PERSONALIZADO"};

    private static final int[] TAMANHOS = {15, 18, 22};          // pequeno, médio, grande
    // primeiro as mais modernas; só aparecem as que existem no computador
    private static final String[] FONTES = {"Bahnschrift", "Segoe UI Variable Display", "Segoe UI",
            "Cascadia Code", "Agency FB", "OCR A Extended", "Consolas",
            "Arial", "Verdana", "Tahoma", "Calibri",
            // macOS (no Windows normalmente não existem, por isso não aparecem)
            "Helvetica Neue", "Avenir Next", "Avenir Next Condensed", "Menlo", "Futura", "Gill Sans"};
    // fontes .ttf/.otf postas na pasta "fontes" ao lado do programa (ex.: Orbitron, Rajdhani, Exo 2)
    private static final ArrayList<String> FONTES_EXTRA = new ArrayList<>();

    private static Color misturar(Color a, Color b, float p) {
        return new Color(
                Math.round(a.getRed() + (b.getRed() - a.getRed()) * p),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * p),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * p));
    }

    private static double luminancia(Color c) {
        return (0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue()) / 255.0;
    }

    // tema personalizado: o utilizador escolhe 3 cores e o resto é calculado
    private static Tema criarPersonalizado(Color fundo, Color destaque, Color texto, boolean comImagem) {
        boolean escuro = luminancia(fundo) < 0.5;
        Tema base = escuro ? ESCURO : CLARO;
        Color textoBotao = luminancia(destaque) > 0.6 ? new Color(20, 20, 20) : Color.WHITE;
        Color menu = escuro ? misturar(fundo, Color.BLACK, 0.3f) : misturar(fundo, texto, 0.07f);
        return new Tema(fundo, misturar(fundo, texto, 0.06f), misturar(fundo, texto, 0.22f),
                misturar(fundo, texto, 0.10f), misturar(fundo, texto, 0.30f), texto,
                destaque, textoBotao, menu, destaque,
                base.reator, base.turbina, base.inlet, comImagem ? IMAGEM : SEM_DECORACAO);
    }

    // tira 3 cores de uma imagem: fundo (média escurecida/clareada), destaque (a cor viva mais
    // presente) e texto (branco ou quase preto, conforme o fundo)
    private static Color[] extrairCores(BufferedImage img) {
        int w = 64, h = 64;
        BufferedImage peq = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = peq.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(img, 0, 0, w, h, null);
        g.dispose();

        long somaR = 0, somaG = 0, somaB = 0;
        Map<Integer, long[]> baldes = new HashMap<>();     // cor arredondada -> {quantidade, somaR, somaG, somaB}
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int rgb = peq.getRGB(x, y);
                int r = (rgb >> 16) & 255, gr = (rgb >> 8) & 255, b = rgb & 255;
                somaR += r; somaG += gr; somaB += b;
                int chave = ((r >> 4) << 8) | ((gr >> 4) << 4) | (b >> 4);
                long[] v = baldes.computeIfAbsent(chave, k -> new long[4]);
                v[0]++; v[1] += r; v[2] += gr; v[3] += b;
            }
        }
        int n = w * h;
        Color media = new Color((int) (somaR / n), (int) (somaG / n), (int) (somaB / n));

        Color destaque = null;
        double melhor = 0;
        for (long[] v : baldes.values()) {
            Color c = new Color((int) (v[1] / v[0]), (int) (v[2] / v[0]), (int) (v[3] / v[0]));
            float[] hsb = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
            if (hsb[1] < 0.3f || hsb[2] < 0.35f) continue;            // ignora cinzentos e cores muito escuras
            double pontos = v[0] * hsb[1] * hsb[1] * hsb[2];      // cores vivas valem mais
            if (pontos > melhor) { melhor = pontos; destaque = c; }
        }
        if (destaque == null) destaque = new Color(0, 120, 255);

        boolean escuro = luminancia(media) < 0.5;
        Color fundo = escuro ? misturar(media, Color.BLACK, 0.45f) : misturar(media, Color.WHITE, 0.6f);
        if (escuro && luminancia(destaque) < 0.35) destaque = misturar(destaque, Color.WHITE, 0.3f);
        if (!escuro && luminancia(destaque) > 0.7) destaque = misturar(destaque, Color.BLACK, 0.3f);
        Color texto = escuro ? new Color(240, 240, 245) : new Color(28, 28, 34);
        return new Color[]{fundo, destaque, texto};
    }

    private static void carregarFontesExtra() {
        java.io.File pasta = Plataforma.recurso("fontes");
        java.io.File[] ficheiros = pasta.listFiles();
        if (ficheiros == null) return;
        GraphicsEnvironment ge = GraphicsEnvironment.getLocalGraphicsEnvironment();
        for (java.io.File f : ficheiros) {
            String n = f.getName().toLowerCase();
            if (!n.endsWith(".ttf") && !n.endsWith(".otf")) continue;
            try {
                Font fonte = Font.createFont(Font.TRUETYPE_FONT, f);
                ge.registerFont(fonte);
                if (!FONTES_EXTRA.contains(fonte.getFamily())) FONTES_EXTRA.add(fonte.getFamily());
            } catch (Exception ex) {
                System.out.println("Fonte inválida: " + f.getName() + " (" + ex.getMessage() + ")");
            }
        }
    }

    // ===================== CONVERSOR =====================
    private JTextField inputDemanda;
    private JTextField inputAjustes;

    private JLabel lblDemanda;
    private JLabel lblAjustes;

    private JButton calcularBtn;
    private JButton dicasBtn;
    private JButton histBtn;                  // o histórico é do conversor: abre-se daqui
    private JButton btnVoltarHist;

    private JLabel resultadoReatorLabel;
    private JLabel resultadoTurbina5Label;
    private JLabel resultadoTurbina6Label;
    private JLabel inletPercentLabel;
    private JPanel resultados;

    // ===================== NAVEGAÇÃO (menu ☰) =====================
    private JPanel barraTopo;
    private JPanel menuLateral;
    private JPanel conteudo;
    private CardLayout cartoes;
    private JButton btnMenu;
    private JLabel lblSecao;
    private final Map<String, JButton> botoesMenu = new LinkedHashMap<>();
    private String secaoAtual = "calcApp";
    private ManualPanel painelManual, painelEmergencia, painelReabastecimento;   // para trocar o PDF quando muda o idioma

    // ===================== HISTÓRICO =====================
    private JTable tabelaHistorico;
    private javax.swing.table.DefaultTableModel modeloHistorico;
    private JScrollPane scrollHistorico;
    private JPanel cartaoHistorico;                       // mostra a tabela ou o aviso "ainda não há cálculos"
    private JLabel lblHistVazio;
    private GraficoHistorico graficoHistorico;            // a "curva" dos cálculos do utilizador
    private JButton btnHistTabela, btnHistGrafico;
    private boolean histEmGrafico = false;
    private JButton btnLimparHist;
    private JButton btnApagarLinha;

    // ===================== CALCULADORA (Cálculo, Funções, Equações, Tabela periódica) =====================
    private PainelCalculadora painelCalc;
    private PainelSimulador painelSimulador;          // simulador de relés (secção do menu)
    private PainelGlossario painelGloss;              // glossário de siglas (vem do site, guardado para usar offline)
    private final java.util.List<Integer> idsHistorico = new ArrayList<>();   // id na base de dados de cada linha da tabela

    // ===================== CONFIGURAÇÕES =====================
    private JLabel lblIdioma, lblTema, lblFonte, lblTamanho;
    private JComboBox<String> seletorIdioma, seletorTema, seletorFonte, seletorTamanho;
    private JLabel lblCorFundo, lblCorDestaque, lblCorTexto;
    private JButton btnCorFundo, btnCorDestaque, btnCorTexto;
    private Color corFundoP, corDestaqueP, corTextoP;   // cores do tema personalizado
    private JLabel lblImagem;
    private JButton btnImagem, btnRemoverImagem;
    private JPanel painelImagem;
    private BufferedImage imagemFundo;                  // imagem do tema personalizado (ou null)
    private BufferedImage imagemCache;                  // a mesma, já no tamanho da janela
    private String temaId;
    private boolean aAtualizar = false;   // evita que os listeners disparem enquanto se reconstroem as listas

    private Idioma idiomaAtual;
    private Tema temaAtual;
    private String fonteAtual;
    private int tamanhoAtual;             // 0 = pequeno, 1 = médio, 2 = grande


    private int ultimoMWt = -1;
    private double ultimaTurbina = -1;
    private int ultimaPercentagem = -1;

    // FILTRO NUMÉRICO
    class NumericFilter extends DocumentFilter {
        private static final int MAX_DIGITOS = 4;

        @Override
        public void insertString(FilterBypass fb, int offset, String string, AttributeSet attr)
                throws BadLocationException {
            if (string == null) return;
            if (string.matches("\\d+")
                    && fb.getDocument().getLength() + string.length() <= MAX_DIGITOS) {
                super.insertString(fb, offset, string, attr);
            }
        }

        @Override
        public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
                throws BadLocationException {
            if (text == null || text.isEmpty()) {
                super.replace(fb, offset, length, text, attrs);
                return;
            }
            if (text.matches("\\d+")
                    && fb.getDocument().getLength() - length + text.length() <= MAX_DIGITOS) {
                super.replace(fb, offset, length, text, attrs);
            }
        }
    }

    // FILTRO DECIMAL (ajustes e turbina real): até 4 dígitos e até 3 casas decimais
    // (ponto ou vírgula); o "-" no início só é aceite se permitirNegativo for true
    class DecimalFilter extends DocumentFilter {
        private static final int MAX_DIGITOS = 4;
        private final boolean permitirNegativo;

        DecimalFilter(boolean permitirNegativo) {
            this.permitirNegativo = permitirNegativo;
        }

        private boolean valido(String texto) {
            return texto.matches((permitirNegativo ? "-?" : "")
                    + "\\d{0," + MAX_DIGITOS + "}([.,]\\d{0,3})?");
        }

        @Override
        public void insertString(FilterBypass fb, int offset, String string, AttributeSet attr)
                throws BadLocationException {
            if (string == null) return;
            String atual = fb.getDocument().getText(0, fb.getDocument().getLength());
            String novo = atual.substring(0, offset) + string + atual.substring(offset);
            if (valido(novo)) super.insertString(fb, offset, string, attr);
        }

        @Override
        public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
                throws BadLocationException {
            String atual = fb.getDocument().getText(0, fb.getDocument().getLength());
            String novo = atual.substring(0, offset) + (text == null ? "" : text) + atual.substring(offset + length);
            if (valido(novo)) super.replace(fb, offset, length, text, attrs);
        }
    }

    // ícone ☰ desenhado à mão (não depende de a fonte ter o símbolo)
    private class IconeMenu implements Icon {
        @Override public int getIconWidth() { return 22; }
        @Override public int getIconHeight() { return 18; }
        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(temaAtual.texto);
            for (int i = 0; i < 3; i++) g2.fillRoundRect(x, y + i * 7, 22, 3, 3, 3);
            g2.dispose();
        }
    }

    // ===================== COMPONENTES MODERNOS =====================

    // desenha uma caixa redonda com contorno. O contorno é feito com duas áreas cheias (e não com uma
    // linha) para ficar igual dos 4 lados mesmo com a escala do Windows a 125 % ou 150 %.
    private static void desenharCaixa(Graphics2D g2, int w, int h, float raio, Color fundo, Color borda, float espessura) {
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g2.setColor(borda);
        g2.fill(new java.awt.geom.RoundRectangle2D.Float(0, 0, w, h, raio, raio));
        g2.setColor(fundo);
        g2.fill(new java.awt.geom.RoundRectangle2D.Float(espessura, espessura, w - 2 * espessura, h - 2 * espessura,
                raio - espessura, raio - espessura));
    }

    // botão de cantos redondos (mais claro ao passar o rato, mais escuro ao carregar)
    private static class BotaoRedondo extends JButton {
        BotaoRedondo() {
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color c = getBackground();
            if (getModel().isPressed()) c = misturar(c, Color.BLACK, 0.2f);
            else if (getModel().isRollover()) c = misturar(c, Color.WHITE, 0.15f);
            desenharCaixa(g2, getWidth(), getHeight(), 14, c, c, 0);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // caixa de texto de cantos redondos
    private static class CampoRedondo extends JTextField {
        Color borda = Color.GRAY;

        CampoRedondo() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            boolean foco = isFocusOwner();
            desenharCaixa(g2, getWidth(), getHeight(), 12, getBackground(), foco ? getSelectionColor() : borda, foco ? 2f : 1f);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    // cartão de cantos redondos (resultados e janelas de aviso)
    private static class Cartao extends JPanel {
        Color borda = Color.GRAY;

        Cartao(LayoutManager l) {
            super(l);
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            desenharCaixa(g2, getWidth(), getHeight(), 18, getBackground(), borda, 1f);
            g2.dispose();
        }
    }

    // fundo das páginas: cor do tema + estrelas (Galaxy) ou granulado (Candy)
    private class PainelFundo extends JPanel {
        PainelFundo(LayoutManager l) {
            super(l);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (temaAtual.decoracao == SEM_DECORACAO) return;

            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            Random rnd = new Random(7);              // sempre a mesma semente: o desenho não "salta"

            if (temaAtual.decoracao == IMAGEM && imagemFundo != null) {
                // a imagem cobre o painel todo (sem deformar) e leva uma camada da cor de fundo por cima
                g2.drawImage(imagemAjustada(w, h), 0, 0, null);
                Color f = temaAtual.fundo;
                g2.setColor(new Color(f.getRed(), f.getGreen(), f.getBlue(), 165));
                g2.fillRect(0, 0, w, h);
            } else if (temaAtual.decoracao == ESTRELAS) {
                float raio = Math.max(w, h) * 0.6f;
                g2.setPaint(new RadialGradientPaint(w * 0.85f, h * 0.15f, raio, new float[]{0f, 1f},
                        new Color[]{new Color(124, 58, 237, 70), new Color(124, 58, 237, 0)}));
                g2.fillRect(0, 0, w, h);
                g2.setPaint(new RadialGradientPaint(w * 0.1f, h * 0.9f, raio * 0.8f, new float[]{0f, 1f},
                        new Color[]{new Color(219, 39, 119, 45), new Color(219, 39, 119, 0)}));
                g2.fillRect(0, 0, w, h);

                int n = w * h / 2200;
                for (int i = 0; i < n; i++) {
                    int x = rnd.nextInt(Math.max(1, w)), y = rnd.nextInt(Math.max(1, h));
                    int a = 70 + rnd.nextInt(186);
                    g2.setColor(new Color(255, 255, 255, a));
                    if (i % 18 == 0) {                       // estrela grande com brilho em cruz
                        g2.fillOval(x - 2, y - 2, 4, 4);
                        g2.setColor(new Color(255, 255, 255, a / 2));
                        g2.drawLine(x - 6, y, x + 6, y);
                        g2.drawLine(x, y - 6, x, y + 6);
                    } else {
                        int t = rnd.nextInt(3) == 0 ? 2 : 1;
                        g2.fillOval(x, y, t, t);
                    }
                }
            } else if (temaAtual.decoracao == GRANULADO) {
                Color[] cores = {new Color(244, 114, 182), new Color(167, 139, 250), new Color(96, 165, 250),
                        new Color(52, 211, 153), new Color(251, 191, 36)};
                int n = w * h / 7000;
                for (int i = 0; i < n; i++) {
                    int x = rnd.nextInt(Math.max(1, w)), y = rnd.nextInt(Math.max(1, h));
                    Color c = cores[rnd.nextInt(cores.length)];
                    Graphics2D gg = (Graphics2D) g2.create();
                    gg.translate(x, y);
                    gg.rotate(rnd.nextDouble() * Math.PI);
                    gg.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 110));
                    gg.fillRoundRect(-6, -2, 12, 4, 4, 4);
                    gg.dispose();
                }
            }
            g2.dispose();
        }
    }

    // seta das listas
    private class IconeSeta implements Icon {
        @Override public int getIconWidth() { return 12; }
        @Override public int getIconHeight() { return 8; }
        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(temaAtual.texto);
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawPolyline(new int[]{x + 1, x + 6, x + 11}, new int[]{y + 1, y + 6, y + 1}, 3);
            g2.dispose();
        }
    }

    // amostra de cor (tema personalizado)
    private class IconeCor implements Icon {
        private final int qual;   // 0 fundo, 1 destaque, 2 texto
        IconeCor(int qual) { this.qual = qual; }
        @Override public int getIconWidth() { return 30; }
        @Override public int getIconHeight() { return 18; }
        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.translate(x, y);
            desenharCaixa(g2, 30, 18, 6, qual == 0 ? corFundoP : qual == 1 ? corDestaqueP : corTextoP,
                    c.getForeground(), 1f);
            g2.dispose();
        }
    }

    // ícone das janelas de aviso: "i" (instruções) ou "!" (erro)
    private static class IconeAviso implements Icon {
        private final Color cor;
        private final boolean erro;
        IconeAviso(Color cor, boolean erro) { this.cor = cor; this.erro = erro; }
        @Override public int getIconWidth() { return 40; }
        @Override public int getIconHeight() { return 40; }
        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(cor);
            g2.fillOval(x, y, 40, 40);
            g2.setColor(Color.WHITE);
            if (erro) {
                g2.fillRoundRect(x + 17, y + 8, 6, 17, 6, 6);
                g2.fillOval(x + 17, y + 28, 6, 6);
            } else {
                g2.fillOval(x + 17, y + 7, 6, 6);
                g2.fillRoundRect(x + 17, y + 16, 6, 17, 6, 6);
            }
            g2.dispose();
        }
    }

    // ponto colorido das listas das instruções
    private static class IconePonto implements Icon {
        private final Color cor;
        IconePonto(Color cor) { this.cor = cor; }
        @Override public int getIconWidth() { return 10; }
        @Override public int getIconHeight() { return 10; }
        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(cor);
            g2.fillOval(x + 1, y + 1, 8, 8);
            g2.dispose();
        }
    }

    private BufferedImage imagemAjustada(int w, int h) {
        if (imagemCache != null && imagemCache.getWidth() == w && imagemCache.getHeight() == h) return imagemCache;
        double escala = Math.max((double) w / imagemFundo.getWidth(), (double) h / imagemFundo.getHeight());
        int iw = (int) Math.ceil(imagemFundo.getWidth() * escala), ih = (int) Math.ceil(imagemFundo.getHeight() * escala);
        BufferedImage nova = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = nova.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(imagemFundo, (w - iw) / 2, (h - ih) / 2, iw, ih, null);
        g.dispose();
        imagemCache = nova;
        return nova;
    }

    private BufferedImage lerImagem(String caminho) {
        if (caminho == null) return null;
        try {
            java.io.File f = new java.io.File(caminho);
            return f.exists() ? ImageIO.read(f) : null;
        } catch (Exception ex) {
            System.out.println("Imagem de fundo inválida: " + ex.getMessage());
            return null;
        }
    }

    private void escolherImagem() {
        // janela "Abrir" do próprio Windows (segue o tema claro/escuro do sistema)
        FileDialog fd = new FileDialog(this, trad(idiomaAtual).get("chooseImage").replace("…", ""), FileDialog.LOAD);
        fd.setFile("*.png;*.jpg;*.jpeg;*.gif;*.bmp");            // filtro no Windows
        fd.setFilenameFilter((pasta, nome) -> nome.toLowerCase().matches(".*\\.(png|jpe?g|gif|bmp)"));
        fd.setVisible(true);
        if (fd.getFile() == null) return;                       // cancelado
        java.io.File ficheiro = new java.io.File(fd.getDirectory(), fd.getFile());

        BufferedImage img = lerImagem(ficheiro.getAbsolutePath());
        if (img == null) {
            mostrarErro(trad(idiomaAtual).get("errGeneric") + ficheiro.getName());
            return;
        }
        imagemFundo = img;
        imagemCache = null;
        prefs.put("imagemFundo", ficheiro.getAbsolutePath());

        // as cores do tema passam a vir da imagem (depois ainda se podem mudar à mão)
        Color[] cores = extrairCores(img);
        corFundoP = cores[0]; corDestaqueP = cores[1]; corTextoP = cores[2];
        prefs.putInt("corFundo", corFundoP.getRGB());
        prefs.putInt("corDestaque", corDestaqueP.getRGB());
        prefs.putInt("corTexto", corTextoP.getRGB());

        temaAtual = construirTema(temaId);
        aplicarTema();
    }

    private void removerImagem() {
        imagemFundo = null;
        imagemCache = null;
        prefs.remove("imagemFundo");
        temaAtual = construirTema(temaId);
        aplicarTema();
    }

    // lista de escolha sem o aspeto antigo do Java: plana, redonda e com seta desenhada
    private void estilizarCombo(JComboBox<String> cb) {
        cb.setUI(new BasicComboBoxUI() {
            @Override
            protected JButton createArrowButton() {
                JButton b = new JButton(new IconeSeta());
                b.setContentAreaFilled(false);
                b.setBorderPainted(false);
                b.setFocusPainted(false);
                b.setOpaque(false);
                b.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 12));
                return b;
            }

            @Override
            protected ComboPopup createPopup() {
                return new BasicComboPopup(comboBox);
            }

            @Override
            public void paint(Graphics g, JComponent c) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                desenharCaixa(g2, c.getWidth(), c.getHeight(), 12, c.getBackground(),
                        comboBox.isPopupVisible() ? temaAtual.botao : temaAtual.campoBorda, 1f);   // azul só com a lista aberta
                g2.dispose();
                super.paint(g, c);
            }

            @Override
            public void paintCurrentValueBackground(Graphics g, Rectangle b, boolean hasFocus) {
                // o fundo já foi pintado em paint()
            }

            @Override
            public void paintCurrentValue(Graphics g, Rectangle b, boolean hasFocus) {
                Object v = comboBox.getSelectedItem();
                if (v == null) return;
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g2.setFont(comboBox.getFont());
                g2.setColor(comboBox.getForeground());
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(v.toString(), b.x + 10, b.y + (b.height - fm.getHeight()) / 2 + fm.getAscent());
                g2.dispose();
            }
        });
        cb.setOpaque(false);
        cb.addPopupMenuListener(new PopupMenuListener() {     // redesenha o contorno ao abrir/fechar
            @Override public void popupMenuWillBecomeVisible(PopupMenuEvent e) { cb.repaint(); }
            @Override public void popupMenuWillBecomeInvisible(PopupMenuEvent e) { cb.repaint(); }
            @Override public void popupMenuCanceled(PopupMenuEvent e) { cb.repaint(); }
        });
        cb.setBorder(BorderFactory.createEmptyBorder(6, 4, 6, 0));
        cb.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
                setBackground(isSelected ? temaAtual.menuSel : temaAtual.campo);
                setForeground(isSelected ? temaAtual.botaoTexto : temaAtual.texto);
                return this;
            }
        });
    }

    public ConversorSwing() {

        // base de dados: se faltar ou estiver estragada, é reposta a partir da cópia do instalador
        switch (Database.verificarBaseDeDados()) {
            case REPOSTA -> {
                EcraCarregamento.fechar();
                JOptionPane.showMessageDialog(null,
                        "A base de dados (database\\Demads.db) estava em falta ou estragada e foi reposta com a original.\n"
                        + "Os históricos e as escolhas anteriores perderam-se.\n\n"
                        + "The database was missing or damaged and has been restored from the original copy.",
                        TITULO, JOptionPane.WARNING_MESSAGE);
                EcraCarregamento.abrir(VERSAO);
            }
            case EM_FALTA -> {
                EcraCarregamento.fechar();
                JOptionPane.showMessageDialog(null,
                        "A base de dados (database\\Demads.db) está em falta e não foi possível repô-la.\n"
                        + "Reinstala a Unifild.\n\n"
                        + "The database is missing and could not be restored. Please reinstall Unifild.",
                        TITULO, JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            }
            default -> { }
        }

        // preferências guardadas
        try {
            idiomaAtual = Idioma.valueOf(prefs.get("idioma", "PT"));
        } catch (IllegalArgumentException e) {
            idiomaAtual = Idioma.PT;
        }
        corFundoP = new Color(prefs.getInt("corFundo", new Color(24, 32, 48).getRGB()));
        corDestaqueP = new Color(prefs.getInt("corDestaque", new Color(0, 190, 160).getRGB()));
        corTextoP = new Color(prefs.getInt("corTexto", new Color(230, 235, 240).getRGB()));
        imagemFundo = lerImagem(prefs.get("imagemFundo", null));
        temaId = prefs.get("tema", "ESCURO");
        temaAtual = construirTema(temaId);
        carregarFontesExtra();
        fonteAtual = Plataforma.fonte(prefs.get("fonte", FONTES[0]));   // no Mac troca por uma que exista
        tamanhoAtual = Math.max(0, Math.min(2, prefs.getInt("tamanho", 1)));
        EcraCarregamento.progresso(10);

        // idioma: guardado na tabela "idioma" do Demads.db.
        // Se nenhum estiver escolhido, é o primeiro arranque: mostra o ecrã das saudações.
        try {
            String codigo = Database.getIdiomaEscolhido();
            if (codigo == null) {
                EcraCarregamento.fechar();          // o ecrã de boas-vindas não pode ficar tapado
                idiomaAtual = escolherIdiomaInicial();
                Database.setIdiomaEscolhido(idiomaAtual.name());
                escolherTemaInicial();
                EcraCarregamento.abrir(VERSAO);
                EcraCarregamento.progresso(15);
            } else {
                idiomaAtual = Idioma.valueOf(codigo);
            }
        } catch (Exception e) {
            // a base de dados não abriu: usa as Preferences como reserva
            System.out.println("Idioma pela base de dados indisponível: " + e.getMessage());
            if (prefs.get("idioma", null) == null) {
                EcraCarregamento.fechar();          // o ecrã de boas-vindas não pode ficar tapado
                idiomaAtual = escolherIdiomaInicial();
                escolherTemaInicial();
                EcraCarregamento.abrir(VERSAO);
                EcraCarregamento.progresso(15);
            }
        }
        prefs.put("idioma", idiomaAtual.name());
        EcraCarregamento.progresso(20);

        setTitle(TITULO);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLayout(new BorderLayout());

        construirBarraTopo();
        construirMenuLateral();

        cartoes = new CardLayout();
        conteudo = new JPanel(cartoes);
        conteudo.add(construirSecaoConversor(), "conv");
        EcraCarregamento.progresso(30);

        boolean temManual = false, temEmergencia = false;
        try {
            painelManual = new ManualPanel("Remaster Manual.pdf", idiomaAtual.name());
            conteudo.add(painelManual, "manual");
            temManual = true;
            EcraCarregamento.progresso(50);
        } catch (Throwable ex) {
            System.out.println("Manual indisponível: " + ex);
        }
        try {
            painelEmergencia = new ManualPanel("Emergency Operating Procedures.pdf", idiomaAtual.name());
            conteudo.add(painelEmergencia, "emerg");
            temEmergencia = true;
        } catch (Throwable ex) {
            System.out.println("Procedimentos de emergência indisponíveis: " + ex);
        }
        // manual de reabastecimento (novo): só aparece no menu quando o PDF estiver na pasta Game-Manual
        boolean temReabastecimento = false;
        if (existeManual(MANUAL_REABASTECIMENTO)) {
            try {
                painelReabastecimento = new ManualPanel(MANUAL_REABASTECIMENTO, idiomaAtual.name());
                conteudo.add(painelReabastecimento, "refuel");
                temReabastecimento = true;
            } catch (Throwable ex) {
                System.out.println("Manual de reabastecimento indisponível: " + ex);
            }
        }
        EcraCarregamento.progresso(70);
        botoesMenu.get("manual").setVisible(temManual);
        botoesMenu.get("emerg").setVisible(temEmergencia);
        botoesMenu.get("refuel").setVisible(temReabastecimento);

        conteudo.add(construirHistorico(), "hist");
        JPanel fundoCalc = new PainelFundo(new BorderLayout());
        painelCalc = new PainelCalculadora();
        painelCalc.setAbrirConversor(() -> mostrarSecao("conv"));
        fundoCalc.add(painelCalc, BorderLayout.CENTER);
        conteudo.add(fundoCalc, "calcApp");
        JPanel fundoSim = new PainelFundo(new BorderLayout());
        painelSimulador = new PainelSimulador();
        fundoSim.add(painelSimulador, BorderLayout.CENTER);
        conteudo.add(fundoSim, "sim");
        JPanel fundoGloss = new PainelFundo(new BorderLayout());
        painelGloss = new PainelGlossario();
        fundoGloss.add(painelGloss, BorderLayout.CENTER);
        conteudo.add(fundoGloss, "gloss");
        conteudo.add(construirConfiguracoes(), "config");
        EcraCarregamento.progresso(85);

        add(barraTopo, BorderLayout.NORTH);
        add(menuLateral, BorderLayout.WEST);
        add(conteudo, BorderLayout.CENTER);
        menuLateral.setVisible(false);            // o menu começa fechado

        mudarIdioma(idiomaAtual);
        aplicarFonte();
        aplicarTema();
        mostrarSecao("calcApp");                  // B6.5: abre nas aplicações da calculadora
        EcraCarregamento.progresso(100);

        Plataforma.definirIcones(this, EcraCarregamento.icones());   // o logótipo em vários tamanhos (no Mac também no Dock)
        Plataforma.prepararSaida();                                // Mac: ⌘Q também guarda a janela

        setMinimumSize(new Dimension(700, 560));
        restaurarJanela();
        setVisible(true);
        EcraCarregamento.fechar();

        // ligação ao site, em segundo plano (sem internet a app funciona na mesma)
        painelGloss.atualizar();                  // glossário mais recente, guardado para usar offline
        verificarAtualizacao();                   // há uma versão nova da app?
    }

    // ===================== ATUALIZAÇÃO AUTOMÁTICA (Windows e Mac) =====================
    private void verificarAtualizacao() {
        if (!Atualizador.suportado()) return;     // Windows e Mac
        new SwingWorker<Atualizador.Versao, Void>() {
            @Override protected Atualizador.Versao doInBackground() throws Exception { return Atualizador.procurar(); }
            @Override protected void done() {
                try {
                    Atualizador.Versao v = get();
                    if (v != null) mostrarAtualizacao(v);
                } catch (Exception ex) {
                    System.out.println("Sem verificação de atualizações: " + ex.getMessage());
                }
            }
        }.execute();
    }

    // janela com as novidades: "Atualizar agora" descarrega o instalador (com progresso), abre-o e fecha a app
    private void mostrarAtualizacao(Atualizador.Versao v) {
        Map<String, String> t = trad(idiomaAtual);
        Tema tm = temaAtual;
        int tam = TAMANHOS[tamanhoAtual];

        JDialog d = new JDialog(this, t.get("updTitle"), true);
        d.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);

        JPanel raiz = new PainelFundo(new BorderLayout());
        raiz.setBackground(tm.fundo);
        raiz.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        Cartao cartao = new Cartao(new BorderLayout(18, 0));
        cartao.setBackground(tm.cartao);
        cartao.borda = tm.botao;
        cartao.setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 26));
        JLabel icone = new JLabel(new IconeAviso(tm.botao, false));
        icone.setVerticalAlignment(SwingConstants.TOP);
        cartao.add(icone, BorderLayout.WEST);

        JPanel texto = new JPanel();
        texto.setOpaque(false);
        texto.setLayout(new BoxLayout(texto, BoxLayout.Y_AXIS));
        int largura = 320 + tam * 6;
        JLabel cab = new JLabel("<html><div style='width:" + largura + "px'>"
                + html(t.get("updText").replace("{0}", v.numero).replace("{1}", Atualizador.VERSAO_APP)) + "</div></html>");
        cab.setFont(new Font(fonteAtual, Font.BOLD, tam + 2));
        cab.setForeground(tm.texto);
        cab.setAlignmentX(Component.LEFT_ALIGNMENT);
        cab.setBorder(BorderFactory.createEmptyBorder(8, 0, 10, 0));
        texto.add(cab);
        if (v.obrigatoria) {
            JLabel ob = new JLabel(t.get("updMandatory"));
            ob.setFont(new Font(fonteAtual, Font.BOLD, tam));
            ob.setForeground(new Color(239, 68, 68));
            ob.setAlignmentX(Component.LEFT_ALIGNMENT);
            ob.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
            texto.add(ob);
        }
        int mostradas = 0;
        for (String linha : v.notas(idiomaAtual.name()).split("\\R")) {
            String l = linha.replaceFirst("^\\s*[-•*]\\s*", "").trim();
            if (l.isEmpty()) continue;
            if (++mostradas > 12) break;                           // as notas todas estão no site (Novidades)
            JLabel p = new JLabel("<html><div style='width:" + (largura - 30) + "px'>" + html(l) + "</div></html>",
                    new IconePonto(tm.botao), SwingConstants.LEFT);
            p.setIconTextGap(12);
            p.setFont(new Font(fonteAtual, Font.PLAIN, tam));
            p.setForeground(tm.texto);
            p.setAlignmentX(Component.LEFT_ALIGNMENT);
            p.setBorder(BorderFactory.createEmptyBorder(4, 2, 4, 0));
            texto.add(p);
        }
        JProgressBar barra = new JProgressBar(0, 100);
        barra.setStringPainted(true);
        barra.setFont(new Font(fonteAtual, Font.BOLD, Math.max(12, tam - 2)));
        barra.setForeground(tm.botao);
        barra.setBackground(tm.campo);
        barra.setBorderPainted(false);
        barra.setAlignmentX(Component.LEFT_ALIGNMENT);
        barra.setVisible(false);
        texto.add(Box.createVerticalStrut(10));
        texto.add(barra);
        cartao.add(texto, BorderLayout.CENTER);
        raiz.add(cartao, BorderLayout.CENTER);

        BotaoRedondo depois = new BotaoRedondo();
        depois.setText(t.get(v.obrigatoria ? "updExit" : "updLater"));
        depois.setFont(new Font(fonteAtual, Font.BOLD, tam));
        depois.setBackground(tm.campo);
        depois.setForeground(tm.texto);
        depois.setBorder(BorderFactory.createEmptyBorder(9, 24, 9, 24));

        BotaoRedondo agora = new BotaoRedondo();
        agora.setText(t.get("updNow"));
        agora.setFont(new Font(fonteAtual, Font.BOLD, tam));
        agora.setBackground(tm.botao);
        agora.setForeground(tm.botaoTexto);
        agora.setBorder(BorderFactory.createEmptyBorder(9, 24, 9, 24));

        // "Mais tarde" fecha a janela; numa atualização obrigatória fecha a app
        Runnable recusar = () -> { d.dispose(); if (v.obrigatoria) { guardarJanela(); System.exit(0); } };
        SwingWorker<?, ?>[] tarefa = {null};
        depois.addActionListener(e -> { if (tarefa[0] != null) tarefa[0].cancel(true); recusar.run(); });
        d.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) { if (tarefa[0] != null) tarefa[0].cancel(true); recusar.run(); }
        });

        agora.addActionListener(e -> {
            agora.setEnabled(false);
            barra.setVisible(true);
            barra.setIndeterminate(true);
            barra.setString(t.get("updDownloadingNoSize"));
            d.pack();
            SwingWorker<java.io.File, Integer> w = new SwingWorker<>() {
                @Override protected java.io.File doInBackground() throws Exception {
                    return Atualizador.descarregar(v, p -> publish(p));
                }
                @Override protected void process(java.util.List<Integer> ps) {
                    int p = ps.get(ps.size() - 1);
                    barra.setIndeterminate(p < 0);
                    if (p >= 0) barra.setValue(p);
                    barra.setString(p < 0 ? t.get("updDownloadingNoSize") : t.get("updDownloading").replace("{0}", String.valueOf(p)));
                }
                @Override protected void done() {
                    if (isCancelled()) return;
                    try {
                        java.io.File instalador = get();
                        barra.setIndeterminate(true);
                        barra.setString(t.get("updInstalling"));
                        Atualizador.instalar(instalador);
                        guardarJanela();
                        System.exit(0);                       // o instalador precisa da app fechada
                    } catch (Exception ex) {
                        Throwable c = ex.getCause() != null ? ex.getCause() : ex;
                        barra.setVisible(false);
                        agora.setEnabled(true);
                        d.pack();
                        mostrarErro(t.get("updError").replace("{0}", String.valueOf(c.getMessage())));
                    }
                }
            };
            tarefa[0] = w;
            w.execute();
        });

        JPanel rodape = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rodape.setOpaque(false);
        rodape.setBorder(BorderFactory.createEmptyBorder(16, 0, 0, 0));
        rodape.add(depois);
        rodape.add(agora);
        raiz.add(rodape, BorderLayout.SOUTH);

        d.setContentPane(raiz);
        Marca.aplicar(raiz);                      // "Unifild" na letra da marca
        d.getRootPane().setDefaultButton(agora);
        d.setResizable(false);
        d.pack();
        d.setLocationRelativeTo(this);
        d.setVisible(true);
    }

    // ===================== TAMANHO E POSIÇÃO DA JANELA =====================
    // Ao fechar, guarda onde a janela estava, o tamanho e se estava maximizada; ao abrir, volta a pô-la assim.
    private Rectangle limitesNormais;      // tamanho e posição sem estar maximizada

    private void restaurarJanela() {
        int x = prefs.getInt("janelaX", Integer.MIN_VALUE), y = prefs.getInt("janelaY", Integer.MIN_VALUE);
        int w = prefs.getInt("janelaL", 800), h = prefs.getInt("janelaA", 640);
        Rectangle r = new Rectangle(x, y, Math.max(w, 700), Math.max(h, 560));
        if (x == Integer.MIN_VALUE || !visivelNumEcra(r)) {
            setSize(r.width, r.height);        // primeira vez, ou o monitor onde estava já não existe: abre ao centro
            setLocationRelativeTo(null);
        } else {
            setBounds(r);
        }
        limitesNormais = getBounds();
        if (prefs.getBoolean("janelaMax", false)) setExtendedState(getExtendedState() | MAXIMIZED_BOTH);

        addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override public void componentMoved(java.awt.event.ComponentEvent e) { lembrarLimites(); }
            @Override public void componentResized(java.awt.event.ComponentEvent e) { lembrarLimites(); }
        });
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override public void windowClosing(java.awt.event.WindowEvent e) { guardarJanela(); }
        });
    }

    private void lembrarLimites() {
        if ((getExtendedState() & (MAXIMIZED_BOTH | ICONIFIED)) == 0) limitesNormais = getBounds();
    }

    private void guardarJanela() {
        Rectangle r = limitesNormais != null ? limitesNormais : getBounds();
        prefs.putInt("janelaX", r.x);
        prefs.putInt("janelaY", r.y);
        prefs.putInt("janelaL", r.width);
        prefs.putInt("janelaA", r.height);
        prefs.putBoolean("janelaMax", (getExtendedState() & MAXIMIZED_BOTH) == MAXIMIZED_BOTH);
        try { prefs.flush(); } catch (Exception ignored) { }
    }

    // pelo menos um bom pedaço da barra de título tem de ficar dentro de algum monitor
    private static boolean visivelNumEcra(Rectangle r) {
        Rectangle titulo = new Rectangle(r.x, r.y, r.width, 40);
        for (GraphicsDevice gd : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
            Rectangle i = gd.getDefaultConfiguration().getBounds().intersection(titulo);
            if (!i.isEmpty() && i.width >= 120 && i.height >= 20) return true;
        }
        return false;
    }

    // ===================== BARRA DE TOPO =====================
    private void construirBarraTopo() {
        barraTopo = new JPanel(new BorderLayout(12, 0));
        barraTopo.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 16));

        btnMenu = new JButton(new IconeMenu());
        btnMenu.setFocusPainted(false);
        btnMenu.setBorderPainted(false);
        btnMenu.setContentAreaFilled(false);
        btnMenu.setPreferredSize(new Dimension(44, 38));
        btnMenu.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btnMenu.addActionListener(e -> alternarMenu());

        lblSecao = new JLabel();
        lblSecao.setFont(new Font(Plataforma.fonte("Segoe UI"), Font.BOLD, 18));

        barraTopo.add(btnMenu, BorderLayout.WEST);
        barraTopo.add(lblSecao, BorderLayout.CENTER);
    }

    // ===================== MENU LATERAL =====================
    // nome do PDF do manual de reabastecimento na pasta Game-Manual
    // (serve "Refueling Manual.pdf", "Refueling Manual_EN.pdf" e as traduções "Refueling Manual_PT.pdf", ...)
    private static final String MANUAL_REABASTECIMENTO = "Refueling Manual.pdf";

    // existe algum PDF deste manual (original ou tradução) na pasta Game-Manual?
    private static boolean existeManual(String ficheiro) {
        String base = ficheiro.substring(0, ficheiro.length() - 4).toLowerCase();
        java.io.File[] fs = Plataforma.recurso("Game-Manual").listFiles();
        if (fs == null) return false;
        for (java.io.File f : fs) {
            String n = f.getName().toLowerCase();
            if (f.isFile() && n.endsWith(".pdf") && (n.equals(base + ".pdf") || n.startsWith(base + "_"))) return true;
        }
        return false;
    }

    private void construirMenuLateral() {
        menuLateral = new JPanel();
        menuLateral.setLayout(new BoxLayout(menuLateral, BoxLayout.Y_AXIS));
        menuLateral.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        menuLateral.setPreferredSize(new Dimension(290, 0));   // ajustada em aplicarFonte()

        for (String id : new String[]{"calcApp", "manual", "emerg", "refuel", "gloss", "sim", "config"}) {   // o conversor e o histórico abrem-se nas aplicações
            JButton b = new JButton();
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setFocusPainted(false);
            b.setBorderPainted(false);
            b.setOpaque(true);
            b.setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 20));
            b.setFont(new Font(Plataforma.fonte("Segoe UI"), Font.BOLD, 16));
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 48));
            b.setAlignmentX(Component.LEFT_ALIGNMENT);
            b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            b.addActionListener(e -> {
                mostrarSecao(id);
                menuLateral.setVisible(false);
                revalidate();
            });
            botoesMenu.put(id, b);

            if ("config".equals(id)) menuLateral.add(Box.createVerticalGlue());   // Configurações fica em baixo
            menuLateral.add(b);
        }
    }

    private void alternarMenu() {
        menuLateral.setVisible(!menuLateral.isVisible());
        revalidate();
        repaint();
    }

    private void mostrarSecao(String id) {
        if ("hist".equals(id)) carregarHistorico();       // lê sempre os cálculos mais recentes
        cartoes.show(conteudo, id);
        // o Enter só carrega em "Calcular" no conversor; na calculadora o Enter é das aplicações
        getRootPane().setDefaultButton("conv".equals(id) ? calcularBtn : null);
        if ("calcApp".equals(id)) painelCalc.aoMostrar();
        secaoAtual = id;
        atualizarTituloSecao();
        pintarMenu();
    }

    private void atualizarTituloSecao() {
        Map<String, String> t = trad(idiomaAtual);
        String chave = switch (secaoAtual) {
            case "manual" -> "tabManual";
            case "emerg" -> "tabEmergency";
            case "refuel" -> "tabRefuel";
            case "sim" -> "menuSim";
            case "gloss" -> "menuGloss";
            case "hist" -> "tabHistory";
            case "calcApp" -> "tabCalcApp";
            case "config" -> "menuSettings";
            default -> "tabConverter";
        };
        lblSecao.setText(t.get(chave));
    }

    // ===================== CONVERSOR =====================
    // o conversor é uma das aplicações: em cima tem o botão para voltar às aplicações (Esc também volta)
    private JButton btnVoltarConv;

    private JPanel construirSecaoConversor() {
        JPanel secao = new PainelFundo(new BorderLayout());
        btnVoltarConv = new BotaoRedondo();
        estilizarBotao(btnVoltarConv);
        btnVoltarConv.addActionListener(e -> voltarAsApps());
        JPanel topo = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        topo.setOpaque(false);
        topo.setBorder(BorderFactory.createEmptyBorder(18, 30, 0, 20));
        topo.add(btnVoltarConv);
        secao.add(topo, BorderLayout.NORTH);
        secao.add(construirConversor(), BorderLayout.CENTER);
        secao.registerKeyboardAction(e -> voltarAsApps(), KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);
        return secao;
    }

    private void voltarAsApps() {
        mostrarSecao("calcApp");
        painelCalc.mostrarApps();
    }

    private JPanel construirConversor() {
        JPanel painel = new JPanel(new GridBagLayout());
        painel.setOpaque(false);                 // o fundo (decoração do tema) é o da secão à volta
        painel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(10, 10, 10, 10);
        c.anchor = GridBagConstraints.NORTHWEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;

        lblDemanda = new JLabel();
        lblAjustes = new JLabel();

        // DEMANDA
        inputDemanda = new CampoRedondo();
        ((AbstractDocument) inputDemanda.getDocument()).setDocumentFilter(new NumericFilter());

        // AJUSTES
        inputAjustes = new CampoRedondo();
        ((AbstractDocument) inputAjustes.getDocument()).setDocumentFilter(new DecimalFilter(true));

        calcularBtn = new BotaoRedondo();
        estilizarBotao(calcularBtn);
        calcularBtn.addActionListener(e -> calcular());

        getRootPane().setDefaultButton(calcularBtn);

        // BOTÃO DE INSTRUÇÕES
        dicasBtn = new BotaoRedondo();
        estilizarBotao(dicasBtn);
        dicasBtn.addActionListener(e -> mostrarInstrucoes());

        histBtn = new BotaoRedondo();
        estilizarBotao(histBtn);
        histBtn.addActionListener(e -> mostrarSecao("hist"));

        resultadoReatorLabel = new JLabel();
        resultadoTurbina5Label = new JLabel();
        resultadoTurbina6Label = new JLabel();
        inletPercentLabel = new JLabel();

        // LAYOUT
        c.gridx = 0; c.gridy = 0;
        painel.add(lblDemanda, c);
        c.gridx = 1;
        painel.add(inputDemanda, c);

        c.gridx = 0; c.gridy = 1;
        painel.add(lblAjustes, c);
        c.gridx = 1;
        painel.add(inputAjustes, c);

        // Calcular · Instruções · Histórico, lado a lado
        JPanel botoes = new JPanel(new GridLayout(1, 3, 20, 0));
        botoes.setOpaque(false);
        botoes.add(calcularBtn);
        botoes.add(dicasBtn);
        botoes.add(histBtn);
        c.gridx = 0; c.gridy = 2; c.gridwidth = 2;
        painel.add(botoes, c);
        c.gridwidth = 1;

        // === CARTÃO DE RESULTADOS ===
        resultados = new Cartao(new GridBagLayout());

        GridBagConstraints r = new GridBagConstraints();
        r.anchor = GridBagConstraints.WEST;
        r.fill = GridBagConstraints.HORIZONTAL;
        r.insets = new Insets(4, 0, 4, 0);
        r.gridx = 0; r.gridwidth = 2; r.weightx = 1;

        r.gridy = 0; resultados.add(resultadoReatorLabel, r);
        r.gridy = 1; resultados.add(resultadoTurbina5Label, r);
        r.gridy = 2; resultados.add(resultadoTurbina6Label, r);
        r.gridy = 3; resultados.add(inletPercentLabel, r);

        c.gridx = 0; c.gridy = 5; c.gridwidth = 2;
        painel.add(resultados, c);

        // empurra tudo para cima
        c.gridy = 6; c.weighty = 1;
        painel.add(Box.createGlue(), c);

        return painel;
    }

    // cores e letra do tema atual, para a calculadora
    private PainelCalculadora.Estilo estiloCalculadora() {
        Tema tm = temaAtual;
        PainelCalculadora.Estilo e = new PainelCalculadora.Estilo();
        e.fundo = tm.fundo;
        e.cartao = tm.cartao;
        e.borda = tm.cartaoBorda;
        e.campo = tm.campo;
        e.campoBorda = tm.campoBorda;
        e.texto = tm.texto;
        e.destaque = tm.botao;
        e.destaqueTexto = tm.botaoTexto;
        e.resultado = tm.reator;
        e.fonte = fonteAtual;
        e.tamanho = TAMANHOS[tamanhoAtual];
        return e;
    }

    // ===================== HISTÓRICO =====================
    private JPanel construirHistorico() {
        JPanel painel = new PainelFundo(new BorderLayout(0, 14));
        painel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        modeloHistorico = new javax.swing.table.DefaultTableModel(0, 4) {
            @Override
            public boolean isCellEditable(int linha, int coluna) {
                return false;                                     // só para consulta
            }
        };
        tabelaHistorico = new JTable(modeloHistorico);
        tabelaHistorico.setFillsViewportHeight(true);
        tabelaHistorico.setShowVerticalLines(false);
        tabelaHistorico.setShowHorizontalLines(false);
        tabelaHistorico.setIntercellSpacing(new Dimension(0, 0));
        tabelaHistorico.setFocusable(false);
        tabelaHistorico.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);    // apaga-se uma linha de cada vez
        tabelaHistorico.getSelectionModel().addListSelectionListener(e -> {
            btnApagarLinha.setEnabled(tabelaHistorico.getSelectedRow() >= 0);
            pintar(btnApagarLinha);
        });
        tabelaHistorico.getTableHeader().setReorderingAllowed(false);
        tabelaHistorico.getTableHeader().setResizingAllowed(false);

        // células: linhas alternadas e a coluna do reator na cor do resultado
        tabelaHistorico.setDefaultRenderer(Object.class, new javax.swing.table.DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tabela, Object valor, boolean selecionada,
                                                           boolean foco, int linha, int coluna) {
                super.getTableCellRendererComponent(tabela, valor, selecionada, false, linha, coluna);
                Tema tm = temaAtual;
                setHorizontalAlignment(SwingConstants.CENTER);
                setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                if (selecionada) {
                    setBackground(tm.menuSel);
                    setForeground(tm.botaoTexto);
                } else {
                    setBackground(linha % 2 == 0 ? tm.cartao : misturar(tm.cartao, tm.texto, 0.05f));
                    setForeground(coluna == 3 ? tm.reator : tm.texto);
                }
                return this;
            }
        });

        // cabeçalho com as cores do tema (o do Swing ignora a cor de fundo nalguns sistemas)
        tabelaHistorico.getTableHeader().setDefaultRenderer(new javax.swing.table.DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tabela, Object valor, boolean selecionada,
                                                           boolean foco, int linha, int coluna) {
                super.getTableCellRendererComponent(tabela, valor, false, false, linha, coluna);
                Tema tm = temaAtual;
                // "Demanda (MWe)" em duas linhas, para caber quando o menu está aberto
                setText("<html><center>" + html(String.valueOf(valor)).replace(" (", "<br>(") + "</center></html>");
                setHorizontalAlignment(SwingConstants.CENTER);
                setOpaque(true);
                setBackground(tm.menuFundo);
                setForeground(tm.texto);
                setFont(tabela.getTableHeader().getFont());
                setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createMatteBorder(0, 0, 1, 0, tm.cartaoBorda),
                        BorderFactory.createEmptyBorder(8, 8, 8, 8)));
                return this;
            }
        });

        scrollHistorico = new JScrollPane(tabelaHistorico);

        lblHistVazio = new JLabel("", SwingConstants.CENTER);

        cartaoHistorico = new JPanel(new CardLayout());
        cartaoHistorico.setOpaque(false);
        cartaoHistorico.add(scrollHistorico, "tabela");
        cartaoHistorico.add(lblHistVazio, "vazio");
        graficoHistorico = new GraficoHistorico();
        cartaoHistorico.add(graficoHistorico, "grafico");

        btnApagarLinha = new BotaoRedondo();
        estilizarBotao(btnApagarLinha);
        btnApagarLinha.addActionListener(e -> apagarLinhaHistorico());

        btnLimparHist = new BotaoRedondo();
        estilizarBotao(btnLimparHist);
        btnLimparHist.addActionListener(e -> limparHistorico());

        JPanel rodape = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rodape.setOpaque(false);
        rodape.add(btnApagarLinha);
        rodape.add(btnLimparHist);

        // em cima: "‹ Conversor" para voltar (o Esc também volta)
        btnVoltarHist = new BotaoRedondo();
        estilizarBotao(btnVoltarHist);
        btnVoltarHist.addActionListener(e -> mostrarSecao("conv"));
        JPanel topo = new JPanel(new BorderLayout());
        topo.setOpaque(false);
        topo.setBorder(BorderFactory.createEmptyBorder(0, 0, 12, 0));
        topo.add(btnVoltarHist, BorderLayout.WEST);
        // à direita: Tabela | Gráfico
        btnHistTabela = new BotaoRedondo();
        btnHistGrafico = new BotaoRedondo();
        estilizarBotao(btnHistTabela);
        estilizarBotao(btnHistGrafico);
        btnHistTabela.addActionListener(e -> { histEmGrafico = false; carregarHistorico(); });
        btnHistGrafico.addActionListener(e -> { histEmGrafico = true; carregarHistorico(); });
        JPanel vistas = new JPanel(new GridLayout(1, 2, 8, 0));
        vistas.setOpaque(false);
        vistas.add(btnHistTabela);
        vistas.add(btnHistGrafico);
        topo.add(vistas, BorderLayout.EAST);
        painel.add(topo, BorderLayout.NORTH);
        painel.registerKeyboardAction(e -> mostrarSecao("conv"),
                KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT);

        painel.add(cartaoHistorico, BorderLayout.CENTER);
        painel.add(rodape, BorderLayout.SOUTH);
        return painel;
    }

    // lê o histórico da base de dados e mostra-o na tabela
    private void carregarHistorico() {
        modeloHistorico.setRowCount(0);
        idsHistorico.clear();
        java.util.List<double[]> pontos = new ArrayList<>();
        for (Object[] r : Database.getHistorico()) {
            // r = {id, data, demanda, ajustes, reator}
            idsHistorico.add((Integer) r[0]);
            double ajuste = Math.round((Double) r[3] * 1000) / 1000.0;   // o float guardado traz "lixo" nas casas decimais
            int reator = (Integer) r[4];
            if (reator > 0) pontos.add(new double[]{((Number) r[2]).doubleValue(), ajuste, reator});
            modeloHistorico.addRow(new Object[]{
                    formatarData((String) r[1]),
                    r[2].toString(),
                    numero(ajuste),
                    reator > 0 ? String.valueOf(reator) : "—"          // 0 = demanda que não estava na tabela
            });
        }

        graficoHistorico.pontos = pontos;
        boolean vazio = modeloHistorico.getRowCount() == 0;
        ((CardLayout) cartaoHistorico.getLayout()).show(cartaoHistorico,
                vazio ? "vazio" : histEmGrafico ? "grafico" : "tabela");
        btnLimparHist.setEnabled(!vazio);
        btnApagarLinha.setEnabled(false);                          // nenhuma linha escolhida depois de recarregar
        btnApagarLinha.setVisible(!histEmGrafico);                 // apagar uma linha só faz sentido na tabela
        marcarVistaHistorico();
        graficoHistorico.repaint();
        pintar(btnLimparHist);                                     // cor de botão desativado
        pintar(btnApagarLinha);
    }

    // apaga só a linha escolhida na tabela
    private void apagarLinhaHistorico() {
        int linha = tabelaHistorico.getSelectedRow();
        if (linha < 0 || linha >= idsHistorico.size()) return;
        Database.apagarHistorico(idsHistorico.get(linha));
        carregarHistorico();
        // escolhe a linha seguinte, para se poderem apagar várias seguidas
        int resto = modeloHistorico.getRowCount();
        if (resto > 0) {
            int nova = Math.min(linha, resto - 1);
            tabelaHistorico.setRowSelectionInterval(nova, nova);
        }
    }

    // a base de dados guarda a hora em UTC ("2026-10-29 11:04:12"); mostra na hora do computador
    private static String formatarData(String bd) {
        if (bd == null) return "";
        try {
            java.time.LocalDateTime utc = java.time.LocalDateTime.parse(bd.replace(' ', 'T'));
            return utc.atZone(java.time.ZoneOffset.UTC)
                    .withZoneSameInstant(java.time.ZoneId.systemDefault())
                    .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
        } catch (Exception e) {
            return bd;
        }
    }

    private void limparHistorico() {
        Map<String, String> t = trad(idiomaAtual);
        if (!confirmar(t.get("histClear"), t.get("histConfirm"), t.get("histDelete"), t.get("cancel"))) return;
        Database.limparHistorico();
        carregarHistorico();
    }

    // cores da tabela do histórico (chamado em aplicarTema)
    // o separador escolhido fica na cor dos botões, o outro na cor das caixas
    private void marcarVistaHistorico() {
        Tema tm = temaAtual;
        JButton[] b = {btnHistTabela, btnHistGrafico};
        for (int i = 0; i < 2; i++) {
            boolean sel = (i == 1) == histEmGrafico;
            b[i].setBackground(sel ? tm.botao : tm.campo);
            b[i].setForeground(sel ? tm.botaoTexto : tm.texto);
        }
    }

    // gráfico do histórico: cada cálculo é um ponto (demanda, reator) e a linha liga-os por ordem de demanda,
    // por cima da curva que a app usa. Passando o rato por um ponto vê-se o cálculo.
    private class GraficoHistorico extends JComponent {
        java.util.List<double[]> pontos = new ArrayList<>();     // {demanda, ajuste, reator}
        private double[] emCima;                                 // ponto debaixo do rato
        private int mx, my;
        private double x0, x1, y0, y1;
        private int esq, dir, topo, base;

        GraficoHistorico() {
            setOpaque(false);
            addMouseMotionListener(new java.awt.event.MouseMotionAdapter() {
                @Override public void mouseMoved(java.awt.event.MouseEvent e) {
                    mx = e.getX(); my = e.getY();
                    double[] perto = null;
                    double melhor = 12 * 12;
                    for (double[] p : pontos) {
                        double dx = px(p[0]) - mx, dy = py(p[2]) - my;
                        if (dx * dx + dy * dy < melhor) { melhor = dx * dx + dy * dy; perto = p; }
                    }
                    if (perto != emCima) { emCima = perto; repaint(); }
                    else if (perto != null) repaint();
                }
            });
            addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseExited(java.awt.event.MouseEvent e) { emCima = null; repaint(); }
            });
        }

        private int px(double v) { return (int) Math.round(esq + (v - x0) / (x1 - x0) * (dir - esq)); }
        private int py(double v) { return (int) Math.round(base - (v - y0) / (y1 - y0) * (base - topo)); }

        @Override
        protected void paintComponent(Graphics g) {
            Tema tm = temaAtual;
            Map<String, String> t = trad(idiomaAtual);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            desenharCaixa(g2, w, h, 14, tm.cartao, tm.cartaoBorda, 1);

            int tam = TAMANHOS[tamanhoAtual];
            Font fPeq = new Font(fonteAtual, Font.PLAIN, Math.max(11, tam - 3));
            Font fNeg = new Font(fonteAtual, Font.BOLD, Math.max(11, tam - 2));
            g2.setFont(fPeq);
            FontMetrics fm = g2.getFontMetrics();

            // limites: sempre a zona da tabela (406 a 1000) e tudo o que o utilizador calculou
            x0 = 400; x1 = 1000;
            y0 = ReatorService.curvaMWt(406); y1 = ReatorService.curvaMWt(1000);
            for (double[] p : pontos) {
                x0 = Math.min(x0, p[0]); x1 = Math.max(x1, p[0]);
                y0 = Math.min(y0, p[2]); y1 = Math.max(y1, p[2]);
            }
            x0 = Math.floor(x0 / 100) * 100; x1 = Math.ceil(x1 / 100) * 100;
            y0 = Math.floor(y0 / 250) * 250; y1 = Math.ceil(y1 / 250) * 250;
            if (x1 <= x0) x1 = x0 + 100;
            if (y1 <= y0) y1 = y0 + 250;

            esq = 18 + fm.stringWidth("0000") + 10;
            dir = w - 28;
            // legenda e nome do eixo y na mesma linha; se não couberem (janela estreita), a legenda desce uma linha
            String[] nomesLeg = {t.get("histCurve"), t.get("histCalcs"), t.get("histWithAdj")};
            int largLeg = 0;
            for (String n : nomesLeg) largLeg += fm.stringWidth(n) + 34;
            String nomeY = semDoisPontos(t.get("reactor")) + " (MWt)";
            int yLeg = 18;
            if (18 + fm.stringWidth(nomeY) + 24 + largLeg > dir) yLeg += fm.getHeight() + 6;
            topo = yLeg + fm.getHeight() + 18;
            base = h - 18 - fm.getHeight() * 2 - 6;              // números e nome do eixo x

            // grelha e números dos eixos
            Color grelha = misturar(tm.cartao, tm.texto, 0.10f);
            Color textoSuave = misturar(tm.texto, tm.cartao, 0.35f);
            for (double x = x0; x <= x1 + 1e-9; x += 100) {
                int X = px(x);
                g2.setColor(grelha); g2.drawLine(X, topo, X, base);
                String s = String.valueOf((int) x);
                g2.setColor(textoSuave); g2.drawString(s, X - fm.stringWidth(s) / 2, base + fm.getAscent() + 4);
            }
            double passoY = (y1 - y0) / 250 > 8 ? 500 : 250;
            for (double y = y0; y <= y1 + 1e-9; y += passoY) {
                int Y = py(y);
                g2.setColor(grelha); g2.drawLine(esq, Y, dir, Y);
                String s = String.valueOf((int) y);
                g2.setColor(textoSuave); g2.drawString(s, esq - 8 - fm.stringWidth(s), Y + fm.getAscent() / 2 - 2);
            }
            // nomes dos eixos
            g2.setColor(textoSuave);
            String nomeX = semDoisPontos(t.get("demand"));
            g2.drawString(nomeX, (esq + dir - fm.stringWidth(nomeX)) / 2, h - 14);
            g2.drawString(nomeY, 18, 18 + fm.getAscent());

            // curva da app (tracejada)
            Shape antes = g2.getClip();
            g2.clipRect(esq - 8, topo - 8, dir - esq + 16, base - topo + 16);   // folga para os pontos na borda
            g2.setColor(misturar(tm.turbina, tm.cartao, 0.15f));
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{7f, 6f}, 0f));
            java.awt.geom.Path2D curva = new java.awt.geom.Path2D.Double();
            for (int d = 406; d <= 1000; d += 5) {
                if (d == 406) curva.moveTo(px(d), py(ReatorService.curvaMWt(d)));
                else curva.lineTo(px(d), py(ReatorService.curvaMWt(d)));
            }
            g2.draw(curva);

            // a "curva" do utilizador: os cálculos sem ajuste, ligados por ordem de demanda
            java.util.List<double[]> semAjuste = new ArrayList<>();
            for (double[] p : pontos) if (p[1] == 0) semAjuste.add(p);
            semAjuste.sort((a, b) -> Double.compare(a[0], b[0]));
            if (semAjuste.size() > 1) {
                g2.setColor(tm.reator);
                g2.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                java.awt.geom.Path2D linha = new java.awt.geom.Path2D.Double();
                linha.moveTo(px(semAjuste.get(0)[0]), py(semAjuste.get(0)[2]));
                for (int i = 1; i < semAjuste.size(); i++) linha.lineTo(px(semAjuste.get(i)[0]), py(semAjuste.get(i)[2]));
                g2.draw(linha);
            }
            // pontos (com ajuste noutra cor)
            for (double[] p : pontos) {
                int X = px(p[0]), Y = py(p[2]);
                int r = p == emCima ? 7 : 5;
                g2.setColor(p[1] == 0 ? tm.reator : tm.inlet);
                g2.fillOval(X - r, Y - r, 2 * r, 2 * r);
                g2.setColor(tm.cartao);
                g2.setStroke(new BasicStroke(1.5f));
                g2.drawOval(X - r, Y - r, 2 * r, 2 * r);
            }
            g2.setClip(antes);

            // legenda em cima, à direita
            String[] nomes = nomesLeg;
            Color[] cores = {tm.turbina, tm.reator, tm.inlet};
            int lx = dir;
            for (int i = nomes.length - 1; i >= 0; i--) {
                lx -= fm.stringWidth(nomes[i]);
                g2.setColor(tm.texto);
                g2.drawString(nomes[i], lx, yLeg + fm.getAscent());
                lx -= 18;
                g2.setColor(cores[i]);
                if (i == 0) {
                    g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1f, new float[]{4f, 3f}, 0f));
                    g2.drawLine(lx, yLeg + fm.getAscent() / 2 + 1, lx + 13, yLeg + fm.getAscent() / 2 + 1);
                } else {
                    g2.fillOval(lx + 2, yLeg + fm.getAscent() / 2 - 4, 9, 9);
                }
                lx -= 16;
            }

            // caixinha com o cálculo debaixo do rato
            if (emCima != null) {
                String l1 = semDoisPontos(t.get("demand")) + ": " + numero(emCima[0]);
                String l2 = semDoisPontos(t.get("adjust")) + ": " + numero(emCima[1]);
                String l3 = semDoisPontos(t.get("reactor")) + ": " + (int) emCima[2] + " MWt";
                g2.setFont(fNeg);
                FontMetrics fb = g2.getFontMetrics();
                int cw = Math.max(fb.stringWidth(l1), Math.max(fb.stringWidth(l2), fb.stringWidth(l3))) + 20;
                int ch = fb.getHeight() * 3 + 14;
                int cx = Math.min(px(emCima[0]) + 12, w - cw - 6), cy = Math.max(6, py(emCima[2]) - ch - 8);
                if (cx < 6) cx = 6;
                g2.setColor(tm.menuFundo);
                g2.fillRoundRect(cx, cy, cw, ch, 10, 10);
                g2.setColor(tm.cartaoBorda);
                g2.setStroke(new BasicStroke(1f));
                g2.drawRoundRect(cx, cy, cw, ch, 10, 10);
                g2.setColor(tm.texto);
                g2.drawString(l1, cx + 10, cy + 7 + fb.getAscent());
                g2.drawString(l2, cx + 10, cy + 7 + fb.getAscent() + fb.getHeight());
                g2.setColor(tm.reator);
                g2.drawString(l3, cx + 10, cy + 7 + fb.getAscent() + fb.getHeight() * 2);
            }
            g2.dispose();
        }
    }

    private void pintarHistorico() {
        Tema tm = temaAtual;
        tabelaHistorico.setBackground(tm.cartao);
        scrollHistorico.getViewport().setBackground(tm.cartao);
        scrollHistorico.setBackground(tm.cartao);
        scrollHistorico.setBorder(BorderFactory.createLineBorder(tm.cartaoBorda));
        tabelaHistorico.getTableHeader().setBackground(tm.menuFundo);
        lblHistVazio.setForeground(misturar(tm.texto, tm.fundo, 0.35f));
        tabelaHistorico.repaint();
        tabelaHistorico.getTableHeader().repaint();
    }

    // "Demanda (MWe):" -> "Demanda (MWe)"
    private static String semDoisPontos(String s) {
        return s.replaceAll(":\\s*$", "").trim();
    }

    // ===================== CONFIGURAÇÕES =====================
    private JPanel construirConfiguracoes() {
        JPanel painel = new PainelFundo(new GridBagLayout());
        painel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(10, 10, 10, 10);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;

        lblIdioma = new JLabel();
        lblTema = new JLabel();
        lblFonte = new JLabel();
        lblTamanho = new JLabel();
        lblCorFundo = new JLabel();
        lblCorDestaque = new JLabel();
        lblCorTexto = new JLabel();

        // IDIOMA
        seletorIdioma = new JComboBox<>();
        for (Idioma i : Idioma.values()) seletorIdioma.addItem(i.getNome());
        seletorIdioma.setSelectedItem(idiomaAtual.getNome());
        seletorIdioma.addActionListener(e -> {
            if (aAtualizar || seletorIdioma.getSelectedItem() == null) return;
            mudarIdioma(Idioma.fromNome(seletorIdioma.getSelectedItem().toString()));
        });

        // TEMA (os nomes são preenchidos em mudarIdioma)
        seletorTema = new JComboBox<>();
        seletorTema.addActionListener(e -> {
            if (aAtualizar || seletorTema.getSelectedIndex() < 0) return;
            temaId = TEMAS[seletorTema.getSelectedIndex()];
            prefs.put("tema", temaId);
            temaAtual = construirTema(temaId);
            atualizarLinhasPersonalizado();
            aplicarTema();
        });

        // CORES DO TEMA PERSONALIZADO (só aparecem com "Personalizado")
        btnCorFundo = criarBotaoCor(0);
        btnCorDestaque = criarBotaoCor(1);
        btnCorTexto = criarBotaoCor(2);

        lblImagem = new JLabel();
        btnImagem = new BotaoRedondo();
        btnImagem.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        btnImagem.addActionListener(e -> escolherImagem());
        btnRemoverImagem = new BotaoRedondo();
        btnRemoverImagem.setBorder(BorderFactory.createEmptyBorder(6, 12, 6, 12));
        btnRemoverImagem.addActionListener(e -> removerImagem());
        painelImagem = new JPanel(new GridLayout(1, 2, 10, 0));
        painelImagem.setOpaque(false);
        painelImagem.add(btnImagem);
        painelImagem.add(btnRemoverImagem);

        // TIPO DE LETRA (só as fontes que existem neste computador)
        seletorFonte = new JComboBox<>();
        Set<String> sistema = new HashSet<>(Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));
        for (String f : FONTES) if (sistema.contains(f)) seletorFonte.addItem(f);
        for (String f : FONTES_EXTRA) {
            if (((DefaultComboBoxModel<String>) seletorFonte.getModel()).getIndexOf(f) < 0) seletorFonte.addItem(f);
        }
        if (seletorFonte.getItemCount() == 0) seletorFonte.addItem(Font.SANS_SERIF);
        if (((DefaultComboBoxModel<String>) seletorFonte.getModel()).getIndexOf(fonteAtual) < 0) {
            fonteAtual = seletorFonte.getItemAt(0);
        }
        seletorFonte.setSelectedItem(fonteAtual);
        seletorFonte.addActionListener(e -> {
            if (aAtualizar || seletorFonte.getSelectedItem() == null) return;
            fonteAtual = seletorFonte.getSelectedItem().toString();
            prefs.put("fonte", fonteAtual);
            aplicarFonte();
        });

        // TAMANHO (os nomes são preenchidos em mudarIdioma)
        seletorTamanho = new JComboBox<>();
        seletorTamanho.addActionListener(e -> {
            if (aAtualizar || seletorTamanho.getSelectedIndex() < 0) return;
            tamanhoAtual = seletorTamanho.getSelectedIndex();
            prefs.putInt("tamanho", tamanhoAtual);
            aplicarFonte();
        });

        for (JComboBox<String> cb : todosCombos()) estilizarCombo(cb);
        seletorIdioma.setMaximumRowCount(16);
        seletorFonte.setMaximumRowCount(12);

        JComponent[][] linhas = {
                {lblIdioma, seletorIdioma},
                {lblTema, seletorTema},
                {lblImagem, painelImagem},
                {lblCorFundo, btnCorFundo},
                {lblCorDestaque, btnCorDestaque},
                {lblCorTexto, btnCorTexto},
                {lblFonte, seletorFonte},
                {lblTamanho, seletorTamanho}
        };
        for (int i = 0; i < linhas.length; i++) {
            c.gridy = i;
            c.gridx = 0; painel.add(linhas[i][0], c);
            c.gridx = 1; painel.add(linhas[i][1], c);
        }

        c.gridy = linhas.length; c.gridx = 0; c.gridwidth = 2; c.weighty = 1;
        painel.add(Box.createGlue(), c);

        atualizarLinhasPersonalizado();
        return painel;
    }

    @SuppressWarnings("unchecked")
    private JComboBox<String>[] todosCombos() {
        return (JComboBox<String>[]) new JComboBox<?>[]{seletorIdioma, seletorTema, seletorFonte, seletorTamanho};
    }

    private JButton criarBotaoCor(int qual) {
        JButton b = new BotaoRedondo();
        b.setIcon(new IconeCor(qual));
        b.setIconTextGap(10);
        b.setHorizontalAlignment(SwingConstants.LEFT);
        b.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
        b.addActionListener(e -> {
            Color atual = qual == 0 ? corFundoP : qual == 1 ? corDestaqueP : corTextoP;
            JLabel lbl = qual == 0 ? lblCorFundo : qual == 1 ? lblCorDestaque : lblCorTexto;
            Color nova = escolherCor(lbl.getText().replace(":", ""), atual);
            if (nova == null) return;
            if (qual == 0) { corFundoP = nova; prefs.putInt("corFundo", nova.getRGB()); }
            else if (qual == 1) { corDestaqueP = nova; prefs.putInt("corDestaque", nova.getRGB()); }
            else { corTextoP = nova; prefs.putInt("corTexto", nova.getRGB()); }
            temaAtual = construirTema(temaId);
            aplicarTema();
        });
        return b;
    }

    // seletor de cores com o aspeto do sistema (Windows ou macOS) em vez do aspeto antigo do Java
    private Color escolherCor(String titulo, Color atual) {
        LookAndFeel antigo = UIManager.getLookAndFeel();
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignorado) {
            // fica com o aspeto normal
        }
        JColorChooser seletor = new JColorChooser(atual);
        final Color[] escolhida = {null};
        JDialog d = JColorChooser.createDialog(this, titulo, true, seletor, e -> escolhida[0] = seletor.getColor(), null);
        try {
            UIManager.setLookAndFeel(antigo);                  // o resto da app não muda
        } catch (Exception ignorado) {
            // nada a fazer
        }
        d.setVisible(true);
        return escolhida[0];
    }

    private static String hex(Color c) {
        return String.format("#%02X%02X%02X", c.getRed(), c.getGreen(), c.getBlue());
    }

    private Tema construirTema(String id) {
        return switch (id) {
            case "CLARO" -> CLARO;
            case "CANDY" -> CANDY;
            case "GALAXY" -> GALAXY;
            case "SOLARIZED" -> SOLARIZED;
            case "PERSONALIZADO" -> criarPersonalizado(corFundoP, corDestaqueP, corTextoP, imagemFundo != null);
            default -> ESCURO;
        };
    }

    private void atualizarLinhasPersonalizado() {
        boolean ver = "PERSONALIZADO".equals(temaId);
        for (JComponent comp : new JComponent[]{lblImagem, painelImagem, lblCorFundo, btnCorFundo,
                lblCorDestaque, btnCorDestaque, lblCorTexto, btnCorTexto}) {
            comp.setVisible(ver);
        }
        btnRemoverImagem.setEnabled(imagemFundo != null);
        btnCorFundo.setText(hex(corFundoP));
        btnCorDestaque.setText(hex(corDestaqueP));
        btnCorTexto.setText(hex(corTextoP));
        revalidate();
    }

    // ===================== ESTILO =====================
    private void estilizarBotao(JButton btn) {
        btn.setFocusPainted(false);
        btn.setBorder(BorderFactory.createEmptyBorder(9, 18, 9, 18));
    }

    // tipo de letra e tamanho do conversor
    private void aplicarFonte() {
        int t = TAMANHOS[tamanhoAtual];
        Font normal = new Font(fonteAtual, Font.PLAIN, t);
        Font negrito = new Font(fonteAtual, Font.BOLD, t);

        for (JComponent comp : new JComponent[]{lblDemanda, lblAjustes,
                inputDemanda, inputAjustes,
                resultadoTurbina5Label, resultadoTurbina6Label, inletPercentLabel}) {
            comp.setFont(normal);
        }
        calcularBtn.setFont(negrito);
        btnVoltarConv.setFont(negrito);
        histBtn.setFont(negrito);
        btnVoltarHist.setFont(negrito);
        btnHistTabela.setFont(negrito);
        btnHistGrafico.setFont(negrito);
        dicasBtn.setFont(negrito);
        resultadoReatorLabel.setFont(new Font(fonteAtual, Font.BOLD, t + 8));

        // o resto da janela também segue o tipo de letra escolhido
        lblSecao.setFont(new Font(fonteAtual, Font.BOLD, t + 3));
        for (JComponent comp : new JComponent[]{lblIdioma, lblTema, lblFonte, lblTamanho,
                lblCorFundo, lblCorDestaque, lblCorTexto, lblImagem}) {
            comp.setFont(normal);
        }
        Font lista = new Font(fonteAtual, Font.PLAIN, Math.max(14, t - 1));
        for (JComboBox<String> cb : todosCombos()) cb.setFont(lista);
        for (JButton b : new JButton[]{btnCorFundo, btnCorDestaque, btnCorTexto, btnImagem, btnRemoverImagem}) b.setFont(lista);

        // menu: a largura acompanha o tamanho da letra para nada ficar cortado
        Font fMenu = new Font(fonteAtual, Font.BOLD, t + 1);
        int largura = 0;
        for (JButton b : botoesMenu.values()) {
            b.setFont(fMenu);
            largura = Math.max(largura, b.getPreferredSize().width);
        }
        menuLateral.setPreferredSize(new Dimension(Math.max(240, largura + 16), 0));

        // histórico
        tabelaHistorico.setFont(normal);
        tabelaHistorico.setRowHeight(t + 18);
        tabelaHistorico.getTableHeader().setFont(negrito);
        lblHistVazio.setFont(normal);
        btnLimparHist.setFont(negrito);
        btnApagarLinha.setFont(negrito);
        painelCalc.aplicarEstilo(estiloCalculadora());
        painelSimulador.aplicarEstilo(estiloCalculadora());
        painelGloss.aplicarEstilo(estiloCalculadora());

        revalidate();
        repaint();
    }

    // aplica as cores do tema a toda a janela (o leitor de PDF mantém as suas)
    private void aplicarTema() {
        Tema tm = temaAtual;

        getContentPane().setBackground(tm.fundo);
        pintar(conteudo);

        barraTopo.setBackground(tm.menuFundo);
        lblSecao.setForeground(tm.texto);
        menuLateral.setBackground(tm.menuFundo);
        pintarMenu();

        resultados.setBackground(tm.cartao);
        ((Cartao) resultados).borda = tm.cartaoBorda;
        resultados.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        // contorno da lista que abre nas caixas de escolha
        for (JComboBox<String> cb : todosCombos()) {
            Object popup = cb.getUI().getAccessibleChild(cb, 0);
            if (popup instanceof JComponent) {
                ((JComponent) popup).setBorder(BorderFactory.createLineBorder(tm.campoBorda));
            }
        }
        atualizarLinhasPersonalizado();
        pintarHistorico();
        painelCalc.aplicarEstilo(estiloCalculadora());
        painelSimulador.aplicarEstilo(estiloCalculadora());
        painelGloss.aplicarEstilo(estiloCalculadora());
        resultadoReatorLabel.setForeground(tm.reator);
        resultadoTurbina5Label.setForeground(tm.turbina);
        resultadoTurbina6Label.setForeground(tm.turbina);
        inletPercentLabel.setForeground(tm.inlet);
        btnVoltarConv.setBackground(tm.campo);           // como o "‹ Aplicações" da calculadora
        btnVoltarConv.setForeground(tm.texto);
        btnVoltarHist.setBackground(tm.campo);
        btnVoltarHist.setForeground(tm.texto);
        marcarVistaHistorico();

        btnMenu.repaint();
        repaint();
    }

    private void pintar(Component comp) {
        if (comp instanceof ManualPanel) return;
        if (comp instanceof PainelCalculadora) return;      // tem o seu próprio estilo (aplicarEstilo)
        if (comp instanceof PainelGlossario) return;        // idem
        Tema tm = temaAtual;

        if (comp instanceof JTextField) {
            JTextField f = (JTextField) comp;
            f.setBackground(tm.campo);
            f.setForeground(tm.texto);
            f.setCaretColor(tm.texto);
            f.setSelectionColor(tm.botao);
            f.setSelectedTextColor(tm.botaoTexto);
            f.setBorder(BorderFactory.createEmptyBorder(6, 10, 6, 10));
            if (f instanceof CampoRedondo) ((CampoRedondo) f).borda = tm.campoBorda;
        } else if (comp instanceof JButton) {
            comp.setBackground(comp.isEnabled() ? tm.botao : misturar(tm.botao, tm.fundo, 0.6f));
            comp.setForeground(tm.botaoTexto);
        } else if (comp instanceof JCheckBox) {
            comp.setBackground(tm.fundo);
            comp.setForeground(tm.texto);
        } else if (comp instanceof JComboBox) {
            comp.setBackground(tm.campo);
            comp.setForeground(tm.texto);
            return;                                   // não mexer no interior da caixa
        } else if (comp instanceof JLabel) {
            comp.setForeground(tm.texto);
        } else if (comp instanceof JPanel) {
            comp.setBackground(tm.fundo);
        }

        if (comp instanceof Container) {
            for (Component filho : ((Container) comp).getComponents()) pintar(filho);
        }
    }

    private void pintarMenu() {
        for (Map.Entry<String, JButton> e : botoesMenu.entrySet()) {
            // o conversor e o histórico fazem parte das aplicações da calculadora
            String sec = "conv".equals(secaoAtual) || "hist".equals(secaoAtual) ? "calcApp" : secaoAtual;
            boolean selecionado = e.getKey().equals(sec);
            JButton b = e.getValue();
            b.setBackground(selecionado ? temaAtual.menuSel : temaAtual.menuFundo);
            b.setForeground(selecionado ? temaAtual.botaoTexto : temaAtual.texto);
        }
    }

    // ===================== PRIMEIRO ARRANQUE: ESCOLHA DO IDIOMA =====================
    // reserva, caso a tabela "idioma" não abra: uma saudação por idioma, pela ordem do enum Idioma (PT, EN, ES, PL, CS, DE, RU, LV, HR, BS, RO, SK, SL, TR)
    private static final String[] SAUDACOES = {
        "Olá", "Hello", "¡Hola!", "Cześć", "Dobrý den", "Hallo", "Привет",
        "Sveiki", "Bok", "Zdravo", "Bună", "Dobrý deň", "Živjo", "Merhaba", "Bonjour", "Ciao"
    };
    private static final String[] CONTINUAR = {
        "Continuar", "Continue", "Continuar", "Dalej", "Pokračovat", "Weiter", "Продолжить",
        "Turpināt", "Nastavi", "Nastavi", "Continuă", "Pokračovať", "Nadaljuj", "Devam et", "Continuer", "Continua"
    };

    // fonte da app, ou "Dialog" se a fonte escolhida não tiver os caracteres (ex.: cirílico)
    private Font fonteQueMostra(String texto, int estilo, int tamanho) {
        Font f = new Font(fonteAtual, estilo, tamanho);
        return f.canDisplayUpTo(texto) == -1 ? f : new Font("Dialog", estilo, tamanho);
    }

    // cartão de uma saudação: realça ao passar o rato e quando está escolhido
    private class CartaoSaudacao extends JPanel {
        boolean escolhido, porCima;

        CartaoSaudacao() {
            setOpaque(false);
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Tema tm = temaAtual;
            Color fundo = escolhido ? misturar(tm.cartao, tm.botao, 0.25f) : tm.cartao;
            Color borda = (escolhido || porCima) ? tm.botao : tm.cartaoBorda;
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            desenharCaixa(g2, getWidth(), getHeight(), 16, fundo, borda, escolhido ? 2.5f : 1f);
            g2.dispose();
        }
    }

    // idioma do Windows, se for um dos 16; senão, null
    private static Idioma idiomaDoSistema() {
        String lingua = java.util.Locale.getDefault().getLanguage().toUpperCase();
        for (Idioma i : Idioma.values()) {
            if (i.name().equals(lingua)) return i;
        }
        return null;
    }

    private Idioma escolherIdiomaInicial() {
        Tema tm = temaAtual;
        int t = TAMANHOS[tamanhoAtual];
        Idioma[] idiomas = Idioma.values();
        Idioma[] escolha = { idiomaDoSistema() };   // sugere o idioma do Windows

        // textos da tabela "idioma"; se a base de dados falhar, ficam os do código
        String[] saud = SAUDACOES.clone(), cont = CONTINUAR.clone(), nomes = new String[idiomas.length];
        for (int i = 0; i < idiomas.length; i++) nomes[i] = idiomas[i].getNome();
        for (String[] linha : Database.getIdiomas()) {
            try {
                int k = Idioma.valueOf(linha[0]).ordinal();
                nomes[k] = linha[1];
                saud[k] = linha[2];
                cont[k] = linha[3];
            } catch (IllegalArgumentException ex) {
                // código que a app não conhece: ignora
            }
        }

        JDialog d = new JDialog((Frame) null, TITULO, true);
        d.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        JPanel raiz = new PainelFundo(new BorderLayout(0, 18));
        raiz.setBackground(tm.fundo);
        raiz.setBorder(BorderFactory.createEmptyBorder(24, 26, 22, 26));

        // até à confirmação, tudo menos as saudações fica em inglês
        JLabel titulo = new JLabel("Choose your language by clicking on your greeting", SwingConstants.CENTER);
        titulo.setFont(new Font(fonteAtual, Font.BOLD, t + 4));
        titulo.setForeground(tm.texto);
        raiz.add(titulo, BorderLayout.NORTH);

        BotaoRedondo continuar = new BotaoRedondo();
        continuar.setFont(new Font(fonteAtual, Font.BOLD, t));
        continuar.setBackground(tm.botao);
        continuar.setForeground(tm.botaoTexto);
        continuar.setBorder(BorderFactory.createEmptyBorder(10, 40, 10, 40));

        JPanel grelha = new JPanel(new GridLayout(0, 4, 12, 12));
        grelha.setOpaque(false);
        CartaoSaudacao[] cartoesSaudacao = new CartaoSaudacao[idiomas.length];

        Runnable atualizar = () -> {
            for (int i = 0; i < idiomas.length; i++) {
                cartoesSaudacao[i].escolhido = idiomas[i] == escolha[0];
                cartoesSaudacao[i].repaint();
            }
            // o botão já aparece na língua escolhida
            String txt = escolha[0] == null ? "Continue" : cont[escolha[0].ordinal()];
            continuar.setFont(fonteQueMostra(txt, Font.BOLD, t));
            continuar.setText(txt);
            continuar.setEnabled(escolha[0] != null);
        };

        for (int i = 0; i < idiomas.length; i++) {
            Idioma idioma = idiomas[i];
            CartaoSaudacao c = new CartaoSaudacao();
            c.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));

            JLabel ola = new JLabel(saud[i]);
            ola.setFont(fonteQueMostra(saud[i], Font.BOLD, t + 6));
            ola.setForeground(tm.texto);
            ola.setAlignmentX(Component.CENTER_ALIGNMENT);

            JLabel nome = new JLabel(nomes[i]);
            nome.setFont(fonteQueMostra(nomes[i], Font.PLAIN, Math.max(11, t - 3)));
            nome.setForeground(misturar(tm.texto, tm.cartao, 0.35f));
            nome.setAlignmentX(Component.CENTER_ALIGNMENT);

            c.add(ola);
            c.add(Box.createVerticalStrut(4));
            c.add(nome);

            c.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    escolha[0] = idioma;
                    atualizar.run();
                    if (e.getClickCount() == 2) d.dispose();   // duplo clique confirma logo
                }

                @Override
                public void mouseEntered(java.awt.event.MouseEvent e) {
                    c.porCima = true;
                    c.repaint();
                }

                @Override
                public void mouseExited(java.awt.event.MouseEvent e) {
                    c.porCima = false;
                    c.repaint();
                }
            });
            cartoesSaudacao[i] = c;
            grelha.add(c);
        }
        raiz.add(grelha, BorderLayout.CENTER);

        continuar.addActionListener(e -> d.dispose());
        JPanel rodape = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        rodape.setOpaque(false);
        rodape.add(continuar);
        raiz.add(rodape, BorderLayout.SOUTH);

        atualizar.run();
        d.setContentPane(raiz);
        d.getRootPane().setDefaultButton(continuar);
        d.setResizable(false);
        d.pack();
        d.setLocationRelativeTo(null);
        d.setVisible(true);   // fica aqui até o utilizador confirmar ou fechar

        // fechou sem escolher: usa o idioma do Windows ou, em último caso, inglês
        return escolha[0] != null ? escolha[0] : Idioma.EN;
    }

    // ===================== PRIMEIRO ARRANQUE: ESCOLHA DO TEMA =====================
    // cartão com uma miniatura do tema (fundo, cartão, botão e nome nas cores desse tema)
    private class CartaoTema extends JComponent {
        final Tema tema;
        final String nome;
        boolean escolhido, porCima;

        CartaoTema(Tema tema, String nome) {
            this.tema = tema;
            this.nome = nome;
            setPreferredSize(new Dimension(190, 120));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int w = getWidth(), h = getHeight();
            Color realce = temaAtual.botao;
            desenharCaixa(g2, w, h, 16, tema.fundo,
                    (escolhido || porCima) ? realce : temaAtual.cartaoBorda, escolhido ? 3f : 1.2f);

            // mini cartão com um "botão" e duas linhas de texto
            Graphics2D m = (Graphics2D) g2.create();
            m.translate(14, 14);
            desenharCaixa(m, w - 28, h - 52, 10, tema.cartao, tema.cartaoBorda, 1f);
            m.setColor(tema.texto);
            m.fillRoundRect(12, 12, (w - 28) / 2, 6, 6, 6);
            m.setColor(misturar(tema.texto, tema.cartao, 0.5f));
            m.fillRoundRect(12, 24, (w - 28) / 3, 5, 5, 5);
            m.setColor(tema.botao);
            m.fillRoundRect(w - 28 - 52, h - 52 - 24, 40, 14, 10, 10);
            m.dispose();

            Font f = fonteQueMostra(nome, Font.BOLD, 14);
            g2.setFont(f);
            g2.setColor(tema.texto);
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(nome, (w - fm.stringWidth(nome)) / 2, h - 14);
            g2.dispose();
        }
    }

    // segundo passo do primeiro arranque: escolher o tema (já na língua escolhida)
    private void escolherTemaInicial() {
        Map<String, String> tr = trad(idiomaAtual);
        int t = TAMANHOS[tamanhoAtual];
        String[] nomes = { tr.get("themeDark"), tr.get("themeLight"), "Candy",
                tr.get("themeGalaxy"), "Solarized Dark", tr.get("themeCustom") };
        JDialog d = new JDialog((Frame) null, TITULO, true);
        d.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);

        JPanel raiz = new PainelFundo(new BorderLayout(0, 18));
        raiz.setBorder(BorderFactory.createEmptyBorder(24, 26, 22, 26));

        JLabel titulo = new JLabel(tr.get("chooseTheme"), SwingConstants.CENTER);
        titulo.setFont(fonteQueMostra(tr.get("chooseTheme"), Font.BOLD, t + 4));
        raiz.add(titulo, BorderLayout.NORTH);

        String cont = CONTINUAR[idiomaAtual.ordinal()];
        for (String[] linha : Database.getIdiomas()) {
            if (linha[0].equals(idiomaAtual.name())) cont = linha[3];
        }
        BotaoRedondo continuar = new BotaoRedondo();
        continuar.setText(cont);
        continuar.setFont(fonteQueMostra(cont, Font.BOLD, t));
        continuar.setBorder(BorderFactory.createEmptyBorder(10, 40, 10, 40));

        JPanel grelha = new JPanel(new GridLayout(2, 3, 14, 14));
        grelha.setOpaque(false);
        CartaoTema[] cartoesTema = new CartaoTema[TEMAS.length];

        // ao escolher, a própria janela muda logo para esse tema (pré-visualização)
        Runnable aplicar = () -> {
            temaAtual = construirTema(temaId);
            raiz.setBackground(temaAtual.fundo);
            titulo.setForeground(temaAtual.texto);
            continuar.setBackground(temaAtual.botao);
            continuar.setForeground(temaAtual.botaoTexto);
            for (int i = 0; i < TEMAS.length; i++) cartoesTema[i].escolhido = TEMAS[i].equals(temaId);
            d.repaint();
        };

        for (int i = 0; i < TEMAS.length; i++) {
            String id = TEMAS[i];
            CartaoTema c = new CartaoTema(construirTema(id), nomes[i]);
            c.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    temaId = id;
                    aplicar.run();
                    if (e.getClickCount() == 2) d.dispose();   // duplo clique confirma logo
                }

                @Override
                public void mouseEntered(java.awt.event.MouseEvent e) {
                    c.porCima = true;
                    c.repaint();
                }

                @Override
                public void mouseExited(java.awt.event.MouseEvent e) {
                    c.porCima = false;
                    c.repaint();
                }
            });
            cartoesTema[i] = c;
            grelha.add(c);
        }
        raiz.add(grelha, BorderLayout.CENTER);

        continuar.addActionListener(e -> d.dispose());
        JPanel rodape = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        rodape.setOpaque(false);
        rodape.add(continuar);
        raiz.add(rodape, BorderLayout.SOUTH);

        if (!Arrays.asList(TEMAS).contains(temaId)) temaId = "ESCURO";
        aplicar.run();
        d.setContentPane(raiz);
        d.getRootPane().setDefaultButton(continuar);
        d.setResizable(false);
        d.pack();
        d.setLocationRelativeTo(null);
        d.setVisible(true);   // fica aqui até confirmar ou fechar

        prefs.put("tema", temaId);
        temaAtual = construirTema(temaId);
    }

    // ===================== JANELAS DE AVISO (com o tema e a letra da app) =====================
    private void mostrarInstrucoes() {
        Map<String, String> t = trad(idiomaAtual);
        String cabecalho = "";
        ArrayList<String> pontos = new ArrayList<>();
        for (String linha : t.get("tipsText").split("\n")) {
            String l = linha.trim();
            if (l.isEmpty()) continue;
            if (l.startsWith("•")) {
                pontos.add(l.substring(1).trim());
            } else if (cabecalho.isEmpty()) {
                // tira o emoji do início (o Java nem sempre o desenha bem); o ícone é desenhado à parte
                int i = 0;
                while (i < l.length() && !Character.isLetter(l.codePointAt(i))) i += Character.charCount(l.codePointAt(i));
                cabecalho = l.substring(i);
            }
        }
        mostrarJanela(t.get("tips"), cabecalho, pontos.toArray(new String[0]), false);
    }

    private void mostrarErro(String msg) {
        String prefixo = trad(idiomaAtual).get("errGeneric");
        String titulo = prefixo.replace(":", "").trim();
        if (msg.startsWith(prefixo)) msg = msg.substring(prefixo.length()).trim();
        mostrarJanela(titulo, msg, new String[0], true);
    }

    private static String html(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void mostrarJanela(String titulo, String cabecalho, String[] pontos, boolean erro) {
        Tema tm = temaAtual;
        int t = TAMANHOS[tamanhoAtual];
        Color corIcone = erro ? new Color(239, 68, 68) : tm.botao;

        JDialog d = new JDialog(this, titulo, true);

        JPanel raiz = new PainelFundo(new BorderLayout());
        raiz.setBackground(tm.fundo);
        raiz.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        Cartao cartao = new Cartao(new BorderLayout(18, 0));
        cartao.setBackground(tm.cartao);
        cartao.borda = erro ? corIcone : tm.cartaoBorda;
        cartao.setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 26));

        JLabel icone = new JLabel(new IconeAviso(corIcone, erro));
        icone.setVerticalAlignment(SwingConstants.TOP);
        cartao.add(icone, BorderLayout.WEST);

        JPanel texto = new JPanel();
        texto.setOpaque(false);
        texto.setLayout(new BoxLayout(texto, BoxLayout.Y_AXIS));

        JLabel cab = new JLabel("<html><div style='width:" + (300 + t * 6) + "px'>" + html(cabecalho) + "</div></html>");
        cab.setFont(new Font(fonteAtual, Font.BOLD, t + 2));
        cab.setForeground(tm.texto);
        cab.setAlignmentX(Component.LEFT_ALIGNMENT);
        cab.setBorder(BorderFactory.createEmptyBorder(8, 0, pontos.length > 0 ? 12 : 0, 0));
        texto.add(cab);

        for (String p : pontos) {
            JLabel l = new JLabel(p, new IconePonto(tm.botao), SwingConstants.LEFT);
            l.setIconTextGap(12);
            l.setFont(new Font(fonteAtual, Font.PLAIN, t));
            l.setForeground(tm.texto);
            l.setAlignmentX(Component.LEFT_ALIGNMENT);
            l.setBorder(BorderFactory.createEmptyBorder(5, 2, 5, 0));
            texto.add(l);
        }
        cartao.add(texto, BorderLayout.CENTER);
        raiz.add(cartao, BorderLayout.CENTER);

        BotaoRedondo ok = new BotaoRedondo();
        ok.setText("OK");
        ok.setFont(new Font(fonteAtual, Font.BOLD, t));
        ok.setBackground(erro ? corIcone : tm.botao);
        ok.setForeground(erro ? Color.WHITE : tm.botaoTexto);
        ok.setBorder(BorderFactory.createEmptyBorder(9, 34, 9, 34));
        ok.addActionListener(e -> d.dispose());

        JPanel rodape = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        rodape.setOpaque(false);
        rodape.setBorder(BorderFactory.createEmptyBorder(16, 0, 0, 0));
        rodape.add(ok);
        raiz.add(rodape, BorderLayout.SOUTH);

        d.setContentPane(raiz);
        d.getRootPane().setDefaultButton(ok);
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.setResizable(false);
        d.pack();
        d.setLocationRelativeTo(this);
        d.setVisible(true);
    }

    // pergunta de sim/não no estilo das outras janelas; devolve true se o utilizador confirmar
    private boolean confirmar(String titulo, String pergunta, String textoSim, String textoNao) {
        Tema tm = temaAtual;
        int t = TAMANHOS[tamanhoAtual];
        Color vermelho = new Color(239, 68, 68);
        boolean[] resposta = {false};

        JDialog d = new JDialog(this, titulo, true);

        JPanel raiz = new PainelFundo(new BorderLayout());
        raiz.setBackground(tm.fundo);
        raiz.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));

        Cartao cartao = new Cartao(new BorderLayout(18, 0));
        cartao.setBackground(tm.cartao);
        cartao.borda = vermelho;
        cartao.setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 26));

        JLabel icone = new JLabel(new IconeAviso(vermelho, true));
        icone.setVerticalAlignment(SwingConstants.TOP);
        cartao.add(icone, BorderLayout.WEST);

        JLabel cab = new JLabel("<html><div style='width:" + (300 + t * 6) + "px'>" + html(pergunta) + "</div></html>");
        cab.setFont(new Font(fonteAtual, Font.BOLD, t + 2));
        cab.setForeground(tm.texto);
        cab.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        cartao.add(cab, BorderLayout.CENTER);
        raiz.add(cartao, BorderLayout.CENTER);

        BotaoRedondo nao = new BotaoRedondo();
        nao.setText(textoNao);
        nao.setFont(new Font(fonteAtual, Font.BOLD, t));
        nao.setBackground(tm.campo);
        nao.setForeground(tm.texto);
        nao.setBorder(BorderFactory.createEmptyBorder(9, 24, 9, 24));
        nao.addActionListener(e -> d.dispose());

        BotaoRedondo sim = new BotaoRedondo();
        sim.setText(textoSim);
        sim.setFont(new Font(fonteAtual, Font.BOLD, t));
        sim.setBackground(vermelho);
        sim.setForeground(Color.WHITE);
        sim.setBorder(BorderFactory.createEmptyBorder(9, 24, 9, 24));
        sim.addActionListener(e -> {
            resposta[0] = true;
            d.dispose();
        });

        JPanel rodape = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        rodape.setOpaque(false);
        rodape.setBorder(BorderFactory.createEmptyBorder(16, 0, 0, 0));
        rodape.add(nao);
        rodape.add(sim);
        raiz.add(rodape, BorderLayout.SOUTH);

        d.setContentPane(raiz);
        d.getRootPane().setDefaultButton(nao);                    // Enter cancela: apagar tem de ser de propósito
        d.getRootPane().registerKeyboardAction(e -> d.dispose(),
                KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.setResizable(false);
        d.pack();
        d.setLocationRelativeTo(this);
        d.setVisible(true);
        return resposta[0];
    }

    // número sem casas decimais inúteis: 350.0 -> "350", 350.5 -> "350.5"
    private static String numero(double valor) {
        return java.math.BigDecimal.valueOf(valor).stripTrailingZeros().toPlainString();
    }

    private void calcular() {
        try {

            String demandaTxt = inputDemanda.getText().trim();

            if (demandaTxt.isEmpty()) {
                mostrarErro(trad(idiomaAtual).get("errRange"));
                return;
            }

            int demanda = Integer.parseInt(demandaTxt);

            if (demanda < 406 || demanda > 1000) {
                mostrarErro(trad(idiomaAtual).get("errRange"));
                return;
            }

            String ajustesTxt = inputAjustes.getText().trim();
            // aceita "2,5" ou "2.5"; vazio ou só "-" / "," conta como 0
            String ajustesNum = ajustesTxt.replace(',', '.');
            double margem = ajustesNum.matches("-?\\.?") ? 0 : Double.parseDouble(ajustesNum);

            Reator reator = ReatorService.calcular(demanda, margem);

            if (reator == null) {
                mostrarErro(trad(idiomaAtual).get("errNotFound"));
                return;
            }

            // o reator nunca pode passar da potência térmica máxima (RBMK-1000: 3200 MWt)
            if (reator.getPotenciaMWt() > ReatorService.REATOR_MAX_MWT) {
                mostrarErro(String.format(trad(idiomaAtual).get("errReactorMax"), ReatorService.REATOR_MAX_MWT));
                return;
            }

            double turbina5 = demanda / 2.0;
            double turbina6 = demanda / 2.0;

            ultimoMWt = reator.getPotenciaMWt();
            resultadoReatorLabel.setText(trad(idiomaAtual).get("reactor") + ultimoMWt + " MWt");

            resultadoTurbina5Label.setText(trad(idiomaAtual).get("turbine5") + " " + turbina5 + " MWe");
            resultadoTurbina6Label.setText(trad(idiomaAtual).get("turbine6") + " " + turbina6 + " MWe");

            int percentagem = ReatorService.calcularPercentagem(reator.getPotenciaMWt());
            inletPercentLabel.setText(trad(idiomaAtual).get("inlet") + " " + percentagem + "%");

            ultimaTurbina = turbina5;
            ultimaPercentagem = percentagem;

        } catch (Exception e) {
            mostrarErro(trad(idiomaAtual).get("errGeneric") + e.getMessage());
        }
    }

    private void mudarIdioma(Idioma idioma) {

        this.idiomaAtual = idioma;
        prefs.put("idioma", idioma.name());
        Database.setIdiomaEscolhido(idioma.name());

        Map<String, String> t = trad(idioma);

        setTitle(TITULO);

        // conversor
        lblDemanda.setText(t.get("demand"));
        lblAjustes.setText(t.get("adjust"));
        calcularBtn.setText(t.get("calculate"));
        dicasBtn.setText(t.get("tips"));
        histBtn.setText(t.get("tabHistory"));
        btnVoltarHist.setText("‹  " + t.get("tabConverter"));
        btnVoltarConv.setText("‹  " + t.get("apps"));

        // menu ☰
        btnMenu.setToolTipText(t.get("menu"));
        botoesMenu.get("manual").setText(t.get("tabManual"));
        botoesMenu.get("emerg").setText(t.get("tabEmergency"));
        botoesMenu.get("refuel").setText(t.get("tabRefuel"));
        botoesMenu.get("sim").setText(t.get("menuSim"));
        botoesMenu.get("calcApp").setText(t.get("tabCalcApp"));
        painelCalc.setTextos(t, idioma == Idioma.PT);     // nomes dos elementos em português só em PT
        painelSimulador.setTextos(t);
        botoesMenu.get("gloss").setText(t.get("menuGloss"));
        painelGloss.setTextos(t);
        botoesMenu.get("config").setText(t.get("menuSettings"));
        atualizarTituloSecao();
        // "Unifild" no meio dos textos fica com a letra da marca (Boldonse)
        SwingUtilities.invokeLater(() -> Marca.aplicar(getContentPane()));

        // histórico
        modeloHistorico.setColumnIdentifiers(new Object[]{
                t.get("histDate"),
                semDoisPontos(t.get("demand")),
                semDoisPontos(t.get("adjust")),
                semDoisPontos(t.get("reactor")) + " (MWt)"
        });
        // a data precisa de mais espaço do que os números
        int[] larguras = {200, 95, 95, 95};
        for (int i = 0; i < larguras.length; i++) {
            tabelaHistorico.getColumnModel().getColumn(i).setPreferredWidth(larguras[i]);
        }
        btnApagarLinha.setText(t.get("histDeleteRow"));
        btnHistTabela.setText(t.get("funcTable"));
        btnHistGrafico.setText(t.get("funcGraph"));
        btnLimparHist.setText(t.get("histClear"));
        lblHistVazio.setText(t.get("histEmpty"));
        if ("hist".equals(secaoAtual)) carregarHistorico();

        // manuais no idioma escolhido (se a tradução existir; senão ficam em inglês)
        if (painelManual != null) painelManual.carregar("Remaster Manual.pdf", idioma.name());
        if (painelEmergencia != null) painelEmergencia.carregar("Emergency Operating Procedures.pdf", idioma.name());
        if (painelReabastecimento != null) painelReabastecimento.carregar(MANUAL_REABASTECIMENTO, idioma.name());

        // configurações
        lblIdioma.setText(t.get("lang"));
        lblTema.setText(t.get("theme"));
        lblFonte.setText(t.get("font"));
        lblTamanho.setText(t.get("fontSize"));

        aAtualizar = true;
        seletorIdioma.setSelectedItem(idioma.getNome());

        seletorTema.removeAllItems();
        seletorTema.addItem(t.get("themeDark"));
        seletorTema.addItem(t.get("themeLight"));
        seletorTema.addItem("Candy");
        seletorTema.addItem(t.get("themeGalaxy"));
        seletorTema.addItem("Solarized Dark (VS Code)");
        seletorTema.addItem(t.get("themeCustom"));
        seletorTema.setSelectedIndex(Math.max(0, Arrays.asList(TEMAS).indexOf(temaId)));

        lblCorFundo.setText(t.get("customBg"));
        lblCorDestaque.setText(t.get("customAccent"));
        lblCorTexto.setText(t.get("customText"));
        lblImagem.setText(t.get("customImage"));
        btnImagem.setText(t.get("chooseImage"));
        btnRemoverImagem.setText(t.get("removeImage"));

        seletorTamanho.removeAllItems();
        seletorTamanho.addItem(t.get("sizeSmall"));
        seletorTamanho.addItem(t.get("sizeMedium"));
        seletorTamanho.addItem(t.get("sizeLarge"));
        seletorTamanho.setSelectedIndex(tamanhoAtual);
        aAtualizar = false;

        // resultados
        if (ultimoMWt == -1) {
            resultadoReatorLabel.setText(t.get("reactor"));
            resultadoTurbina5Label.setText(t.get("turbine5"));
            resultadoTurbina6Label.setText(t.get("turbine6"));
            inletPercentLabel.setText(t.get("inlet"));
        } else {
            resultadoReatorLabel.setText(t.get("reactor") + ultimoMWt + " MWt");
            resultadoTurbina5Label.setText(t.get("turbine5") + " " + ultimaTurbina + " MWe");
            resultadoTurbina6Label.setText(t.get("turbine6") + " " + ultimaTurbina + " MWe");
            inletPercentLabel.setText(t.get("inlet") + " " + ultimaPercentagem + "%");
        }

        aplicarFonte();      // textos novos podem mudar a largura do menu
    }

    public static void main(String[] args) {
        Plataforma.prepararArranque();      // macOS: nome da app e aspeto do sistema (no Windows não faz nada)
        // o ecrã de carregamento aparece primeiro; a janela principal é construída a seguir
        SwingUtilities.invokeLater(() -> {
            EcraCarregamento.abrir(VERSAO);
            new ConversorSwing();
        });
    }
}
