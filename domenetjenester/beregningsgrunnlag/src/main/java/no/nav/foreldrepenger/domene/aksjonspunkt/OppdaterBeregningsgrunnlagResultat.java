package no.nav.foreldrepenger.domene.aksjonspunkt;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class OppdaterBeregningsgrunnlagResultat {

    private LocalDate skjæringstidspunkt;
    private final BeregningsgrunnlagEndring beregningsgrunnlagEndring;
    private final List<BeregningAktivitetEndring> beregningAktivitetEndringer;
    private final FaktaOmBeregningVurderinger faktaOmBeregningVurderinger;
    private final VarigEndretNæringVurdering varigEndretNæringVurdering;
    // TODO refusjonoverstyringEndring skal erstattes av overstyrtRefusjonEndring i løpet av arbeidet med refusjonsepos tfp-6403
    private final RefusjonoverstyringEndring refusjonoverstyringEndring;
    private final OverstyrtRefusjonEndring overstyrtRefusjonEndring;

    public OppdaterBeregningsgrunnlagResultat(BeregningsgrunnlagEndring beregningsgrunnlagEndring,
                                              FaktaOmBeregningVurderinger faktaOmBeregningVurderinger,
                                              VarigEndretNæringVurdering varigEndretNæringVurdering,
                                              RefusjonoverstyringEndring refusjonoverstyringEndring,
                                              List<BeregningAktivitetEndring> beregningAktivitetEndringer,
                                              OverstyrtRefusjonEndring overstyrtRefusjonEndring) {
        this.beregningsgrunnlagEndring = beregningsgrunnlagEndring;
        this.faktaOmBeregningVurderinger = faktaOmBeregningVurderinger;
        this.refusjonoverstyringEndring = refusjonoverstyringEndring;
        this.varigEndretNæringVurdering = varigEndretNæringVurdering;
        this.beregningAktivitetEndringer = beregningAktivitetEndringer;
        this.overstyrtRefusjonEndring = overstyrtRefusjonEndring;
    }

    public Optional<BeregningsgrunnlagEndring> getBeregningsgrunnlagEndring() {
        return Optional.ofNullable(beregningsgrunnlagEndring);
    }

    public Optional<FaktaOmBeregningVurderinger> getFaktaOmBeregningVurderinger() {
        return Optional.ofNullable(faktaOmBeregningVurderinger);
    }

    public Optional<VarigEndretNæringVurdering> getVarigEndretNæringVurdering() {
        return Optional.ofNullable(varigEndretNæringVurdering);
    }

    @Deprecated
    // TODO refusjonoverstyringEndring skal erstattes av overstyrtRefusjonEndring i løpet av arbeidet med refusjonsepos tfp-6403
    public Optional<RefusjonoverstyringEndring> getRefusjonoverstyringEndring() {
        return Optional.ofNullable(refusjonoverstyringEndring);
    }

    public Optional<OverstyrtRefusjonEndring> getOverstyrtRefusjonEndring() {
        return Optional.ofNullable(overstyrtRefusjonEndring);
    }

    public List<BeregningAktivitetEndring> getBeregningAktivitetEndringer() {
        return beregningAktivitetEndringer;
    }

    public LocalDate getSkjæringstidspunkt() {
        return skjæringstidspunkt;
    }

    public void setSkjæringstidspunkt(LocalDate skjæringstidspunkt) {
        this.skjæringstidspunkt = skjæringstidspunkt;
    }

}
