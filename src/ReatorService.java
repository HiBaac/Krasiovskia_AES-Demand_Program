public class ReatorService {

    public static final int REATOR_MAX_MWT = 3200;     // potência térmica máxima do reator

    // curva medida no jogo depois do patch (demanda 432 -> 1697, 612 -> 2160, 993 -> 3171 MWt),
    // a mesma que gerou a base de dados nova; serve para os ajustes em MWe
    static double curvaMWt(double demandaMWe) {
        return 627.1335 + 2.41293961 * demandaMWe + 0.000149908846 * demandaMWe * demandaMWe;
    }

    // Beta 6.1: o modo Lights Out saiu do jogo num patch, por isso o cálculo é só demanda + ajustes
    public static Reator calcular(int demandaMWe, double margem) {

        Integer potenciaBD = Database.getValorPorId(demandaMWe);

        if (potenciaBD == null) {
            Database.inserirHistorico(demandaMWe, 0, (float) margem);
            return null;
        }

        Reator reator = new Reator(potenciaBD, demandaMWe);
        reator.aplicarMargem(margem);

        // acima do máximo é um erro: não fica no histórico
        if (reator.getPotenciaMWt() <= REATOR_MAX_MWT) {
            Database.inserirHistorico(demandaMWe, reator.getPotenciaMWt(), (float) margem);
        }

        return reator;
    }

    // abertura da inlet valve: depois do patch segue a potência do REATOR e não a da turbina
    // (testado no jogo: demanda 410 -> 1642 MWt -> válvula a cerca de 50-51%)
    public static int calcularPercentagem(int potenciaMWt) {
        return (int) Math.round(potenciaMWt * 100.0 / REATOR_MAX_MWT);
    }
}
