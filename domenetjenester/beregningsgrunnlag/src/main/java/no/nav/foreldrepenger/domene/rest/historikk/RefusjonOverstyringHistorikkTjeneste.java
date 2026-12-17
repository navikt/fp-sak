package no.nav.foreldrepenger.domene.rest.historikk;

import static no.nav.foreldrepenger.behandlingslager.behandling.historikk.HistorikkinnslagLinjeBuilder.LINJESKIFT;

import java.util.ArrayList;
import java.util.List;

import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;

import no.nav.foreldrepenger.behandling.BehandlingReferanse;
import no.nav.foreldrepenger.behandlingslager.behandling.historikk.HistorikkAktør;
import no.nav.foreldrepenger.behandlingslager.behandling.historikk.Historikkinnslag;
import no.nav.foreldrepenger.behandlingslager.behandling.historikk.HistorikkinnslagLinjeBuilder;
import no.nav.foreldrepenger.behandlingslager.behandling.historikk.HistorikkinnslagRepository;
import no.nav.foreldrepenger.behandlingslager.behandling.skjermlenke.SkjermlenkeType;
import no.nav.foreldrepenger.domene.aksjonspunkt.OppdaterBeregningsgrunnlagResultat;
import no.nav.foreldrepenger.domene.aksjonspunkt.OverstyrtRefusjonEndring;
import no.nav.foreldrepenger.domene.aksjonspunkt.OverstyrtRefusjonEndring.RefusjonOverstyrtAndelEndring;
import no.nav.foreldrepenger.domene.aksjonspunkt.OverstyrtRefusjonEndring.RefusjonOverstyrtPeriode;
import no.nav.foreldrepenger.domene.arbeidsforhold.InntektArbeidYtelseTjeneste;
import no.nav.foreldrepenger.domene.iay.modell.ArbeidsforholdOverstyring;
import no.nav.vedtak.konfig.Tid;

/**
 * Lager historikk for overstyring av refusjon.
 */
@Dependent
public class RefusjonOverstyringHistorikkTjeneste {

    private HistorikkinnslagRepository historikkinnslagRepository;
    private ArbeidsgiverHistorikkinnslag arbeidsgiverHistorikkinnslag;
    private InntektArbeidYtelseTjeneste inntektArbeidYtelseTjeneste;

    public RefusjonOverstyringHistorikkTjeneste() {
        // CDI
    }

    @Inject
    public RefusjonOverstyringHistorikkTjeneste(HistorikkinnslagRepository historikkinnslagRepository,
                                                ArbeidsgiverHistorikkinnslag arbeidsgiverHistorikkinnslag,
                                                InntektArbeidYtelseTjeneste inntektArbeidYtelseTjeneste) {
        this.historikkinnslagRepository = historikkinnslagRepository;
        this.arbeidsgiverHistorikkinnslag = arbeidsgiverHistorikkinnslag;
        this.inntektArbeidYtelseTjeneste = inntektArbeidYtelseTjeneste;
    }

    public void lagHistorikk(BehandlingReferanse behandlingReferanse, OppdaterBeregningsgrunnlagResultat oppdatering, String begrunnelse) {
        var linjer = byggHistorikkForEndring(behandlingReferanse.behandlingId(), oppdatering);
        if (linjer.isEmpty()) {
            return;
        }

        var historikkinnslag = new Historikkinnslag.Builder().medAktør(HistorikkAktør.SAKSBEHANDLER)
            .medFagsakId(behandlingReferanse.fagsakId())
            .medBehandlingId(behandlingReferanse.behandlingId())
            .medTittel(SkjermlenkeType.FAKTA_OM_REFUSJON)
            .medLinjer(linjer)
            .addLinje(LINJESKIFT)
            .addLinje(begrunnelse)
            .build();
        historikkinnslagRepository.lagre(historikkinnslag);
    }

    private List<HistorikkinnslagLinjeBuilder> byggHistorikkForEndring(Long behandlingId, OppdaterBeregningsgrunnlagResultat oppdatering) {
        var endringer = oppdatering.getOverstyrtRefusjonEndring().map(OverstyrtRefusjonEndring::refusjonOverstyrtAndelEndringer).orElse(List.of());
        if (endringer.isEmpty()) {
            return List.of();
        }

        var arbeidsforholdOverstyringer = inntektArbeidYtelseTjeneste.hentGrunnlag(behandlingId).getArbeidsforholdOverstyringer();
        var linjer = new ArrayList<HistorikkinnslagLinjeBuilder>();
        linjer.add(new HistorikkinnslagLinjeBuilder().bold("Overstyrt fakta om refusjon"));
        for (var andel : endringer) {
            linjer.add(LINJESKIFT);
            linjer.add(new HistorikkinnslagLinjeBuilder().bold(lagArbeidsgiverOverskrift(andel, arbeidsforholdOverstyringer)));
            var opphørsperiode = andel.refusjonsperioder().stream()
                .filter(periode -> periode.refusjonPrMnd().signum() == 0 && Tid.TIDENES_ENDE.equals(periode.tom()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Mangler opphørsperiode for overstyrt refusjon"));
            linjer.add(lagOpphørslinje(opphørsperiode));
        }
        return linjer;
    }

    private String lagArbeidsgiverOverskrift(RefusjonOverstyrtAndelEndring andel, List<ArbeidsforholdOverstyring> arbeidsforholdOverstyringer) {
        var overstyringerForAndel = arbeidsforholdOverstyringer.stream()
            .filter(overstyring -> andel.arbeidsgiver().equals(overstyring.getArbeidsgiver()))
            .filter(overstyring -> andel.arbeidsforholdRef().equals(overstyring.getArbeidsforholdRef()))
            .toList();
        var arbeidsgiverTekst = arbeidsgiverHistorikkinnslag.lagTekstForArbeidsgiver(andel.arbeidsgiver(), overstyringerForAndel);
        if (!andel.arbeidsforholdRef().gjelderForSpesifiktArbeidsforhold()) {
            return arbeidsgiverTekst;
        }
        var referanse = andel.arbeidsforholdRef().getReferanse();
        return arbeidsgiverTekst + " - arbeidsforhold ..." + referanse.substring(referanse.length() - 4);
    }

    private HistorikkinnslagLinjeBuilder lagOpphørslinje(RefusjonOverstyrtPeriode periode) {
        var linje = new HistorikkinnslagLinjeBuilder().tekst("Refusjon opphører fra og med").bold(periode.fom());
        if (periode.utfallÅrsak() != null) {
            linje.tekst("(" + periode.utfallÅrsak().getNavn() + ")");
        }
        return linje;
    }

}
