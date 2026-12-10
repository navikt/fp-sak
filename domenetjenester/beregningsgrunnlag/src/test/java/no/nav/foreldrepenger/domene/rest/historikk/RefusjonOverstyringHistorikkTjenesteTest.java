package no.nav.foreldrepenger.domene.rest.historikk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import no.nav.foreldrepenger.behandling.BehandlingReferanse;
import no.nav.foreldrepenger.behandlingslager.behandling.BehandlingStatus;
import no.nav.foreldrepenger.behandlingslager.behandling.BehandlingType;
import no.nav.foreldrepenger.behandlingslager.behandling.historikk.Historikkinnslag;
import no.nav.foreldrepenger.behandlingslager.behandling.historikk.HistorikkinnslagLinje;
import no.nav.foreldrepenger.behandlingslager.behandling.historikk.HistorikkinnslagRepository;
import no.nav.foreldrepenger.behandlingslager.behandling.personopplysning.RelasjonsRolleType;
import no.nav.foreldrepenger.behandlingslager.behandling.skjermlenke.SkjermlenkeType;
import no.nav.foreldrepenger.behandlingslager.fagsak.FagsakYtelseType;
import no.nav.foreldrepenger.behandlingslager.virksomhet.Arbeidsgiver;
import no.nav.foreldrepenger.behandlingslager.virksomhet.OrgNummer;
import no.nav.foreldrepenger.domene.aksjonspunkt.OppdaterBeregningsgrunnlagResultat;
import no.nav.foreldrepenger.domene.aksjonspunkt.OverstyrtRefusjonEndring;
import no.nav.foreldrepenger.domene.aksjonspunkt.OverstyrtRefusjonEndring.RefusjonOverstyrtAndelEndring;
import no.nav.foreldrepenger.domene.aksjonspunkt.OverstyrtRefusjonEndring.RefusjonOverstyrtPeriode;
import no.nav.foreldrepenger.domene.arbeidsforhold.InntektArbeidYtelseTjeneste;
import no.nav.foreldrepenger.domene.iay.modell.ArbeidsforholdOverstyringBuilder;
import no.nav.foreldrepenger.domene.iay.modell.InntektArbeidYtelseGrunnlag;
import no.nav.foreldrepenger.domene.iay.modell.InntektArbeidYtelseGrunnlagBuilder;
import no.nav.foreldrepenger.domene.typer.AktørId;
import no.nav.foreldrepenger.domene.typer.InternArbeidsforholdRef;
import no.nav.foreldrepenger.domene.typer.Saksnummer;
import no.nav.folketrygdloven.kalkulus.kodeverk.RefusjonUtfallÅrsak;
import no.nav.vedtak.konfig.Tid;

class RefusjonOverstyringHistorikkTjenesteTest {

    // TODO: Gå gjennom testene og se om noe kan gjøres bedre

    private static final String ORGNR_1 = "889640782";
    private static final String ORGNR_2 = "311343483";
    private static final InternArbeidsforholdRef ARBEIDSFORHOLD_REF_1 = InternArbeidsforholdRef.namedRef("ref1");
    private static final InternArbeidsforholdRef ARBEIDSFORHOLD_REF_2 = InternArbeidsforholdRef.namedRef("ref2");
    private static final LocalDate FOM = LocalDate.of(2024, 1, 1);
    private static final BigDecimal REFUSJON_PR_MND = BigDecimal.valueOf(12500);
    private static final BehandlingReferanse BEHANDLING_REFERANSE = new BehandlingReferanse(
        new Saksnummer("123456789"), 25L, FagsakYtelseType.FORELDREPENGER, 12L, UUID.randomUUID(),
        BehandlingStatus.UTREDES, BehandlingType.FØRSTEGANGSSØKNAD, null, AktørId.dummy(), RelasjonsRolleType.MORA);

    private final HistorikkinnslagRepository historikkinnslagRepository = mock(HistorikkinnslagRepository.class);
    private final ArbeidsgiverHistorikkinnslag arbeidsgiverHistorikkinnslag = mock(ArbeidsgiverHistorikkinnslag.class);
    private final InntektArbeidYtelseTjeneste inntektArbeidYtelseTjeneste = mock(InntektArbeidYtelseTjeneste.class);
    private Arbeidsgiver arbeidsgiver1;
    private Arbeidsgiver arbeidsgiver2;
    private final RefusjonOverstyringHistorikkTjeneste tjeneste = new RefusjonOverstyringHistorikkTjeneste(
        historikkinnslagRepository, arbeidsgiverHistorikkinnslag, inntektArbeidYtelseTjeneste);

    @BeforeEach
    void setUp() {
        arbeidsgiver1 = lagArbeidsgiver(ORGNR_1, "Arbeidsgiver 1");
        arbeidsgiver2 = lagArbeidsgiver(ORGNR_2, "Arbeidsgiver 2");
    }

    @Test
    void lager_ett_innslag_i_andelenes_rekkefølge_med_begrunnelse_en_gang() {
        var overstyringer = List.of(
            new RefusjonOverstyrtAndelEndring(arbeidsgiver1, ARBEIDSFORHOLD_REF_1, List.of(
                new RefusjonOverstyrtPeriode(FOM, LocalDate.of(2024, 3, 31),
                    REFUSJON_PR_MND, RefusjonUtfallÅrsak.AVTALT_MED_ARBEIDSGIVER),
                new RefusjonOverstyrtPeriode(LocalDate.of(2024, 4, 1), LocalDate.of(2024, 12, 31),
                    BigDecimal.valueOf(9800), null))),
            new RefusjonOverstyrtAndelEndring(arbeidsgiver2, InternArbeidsforholdRef.nullRef(), List.of(
                new RefusjonOverstyrtPeriode(LocalDate.of(2024, 2, 1), LocalDate.of(2024, 12, 31),
                    BigDecimal.valueOf(4300), null))),
            new RefusjonOverstyrtAndelEndring(arbeidsgiver1, ARBEIDSFORHOLD_REF_2, List.of(
                new RefusjonOverstyrtPeriode(LocalDate.of(2025, 1, 1), LocalDate.of(2025, 6, 30),
                    BigDecimal.valueOf(7200), null))));
        var oppdatering = new OppdaterBeregningsgrunnlagResultat(null, null, null, null, List.of(),
            new OverstyrtRefusjonEndring(overstyringer));

        when(inntektArbeidYtelseTjeneste.hentGrunnlag(anyLong())).thenReturn(InntektArbeidYtelseGrunnlagBuilder.nytt().build());

        tjeneste.lagHistorikk(BEHANDLING_REFERANSE, oppdatering, "Saksbehandlerens begrunnelse");

        var captor = ArgumentCaptor.forClass(Historikkinnslag.class);
        verify(historikkinnslagRepository, times(1)).lagre(captor.capture());
        var historikkinnslag = captor.getValue();
        assertThat(historikkinnslag.getSkjermlenke()).isEqualTo(SkjermlenkeType.FAKTA_OM_REFUSJON);
        var tekster = historikkinnslag.getLinjer().stream().map(HistorikkinnslagLinje::getTekst).toList();
        assertThat(tekster).containsExactly(
            "__Arbeidsgiver 1 (889640782) - arbeidsforhold ..." + sisteFireTegn(ARBEIDSFORHOLD_REF_1) + "__.",
            "Refusjon gjelder fra __01.01.2024__ til __31.03.2024__ med __12 500 kr__ per måned. "
                + "Årsak til overstyring: __Avtalt med arbeidsgiver__.",
            "Refusjon gjelder fra __01.04.2024__ til __31.12.2024__ med __9 800 kr__ per måned.",
            "__Arbeidsgiver 2 (311343483)__.",
            "Refusjon gjelder fra __01.02.2024__ til __31.12.2024__ med __4 300 kr__ per måned.",
            "__Arbeidsgiver 1 (889640782) - arbeidsforhold ..." + sisteFireTegn(ARBEIDSFORHOLD_REF_2) + "__.",
            "Refusjon gjelder fra __01.01.2025__ til __30.06.2025__ med __7 200 kr__ per måned.",
            "Saksbehandlerens begrunnelse.");
    }

    @Test
    void bruker_riktig_overstyring_for_manuelt_registrerte_arbeidsforhold() {
        var arbeidsgiver = Arbeidsgiver.virksomhet(OrgNummer.KUNSTIG_ORG);
        var overstyring1 = ArbeidsforholdOverstyringBuilder.oppdatere(Optional.empty())
            .medArbeidsgiver(arbeidsgiver).medArbeidsforholdRef(ARBEIDSFORHOLD_REF_1)
            .medAngittArbeidsgiverNavn("Manuell arbeidsgiver 1").build();
        var overstyring2 = ArbeidsforholdOverstyringBuilder.oppdatere(Optional.empty())
            .medArbeidsgiver(arbeidsgiver).medArbeidsforholdRef(ARBEIDSFORHOLD_REF_2)
            .medAngittArbeidsgiverNavn("Manuell arbeidsgiver 2").build();
        var annenArbeidsgiverOverstyring = ArbeidsforholdOverstyringBuilder.oppdatere(Optional.empty())
            .medArbeidsgiver(arbeidsgiver1).medArbeidsforholdRef(ARBEIDSFORHOLD_REF_1).build();
        var grunnlag = mock(InntektArbeidYtelseGrunnlag.class);
        when(grunnlag.getArbeidsforholdOverstyringer()).thenReturn(
            List.of(annenArbeidsgiverOverstyring, overstyring2, overstyring1));
        when(inntektArbeidYtelseTjeneste.hentGrunnlag(anyLong())).thenReturn(grunnlag);
        when(arbeidsgiverHistorikkinnslag.lagTekstForArbeidsgiver(arbeidsgiver, List.of(overstyring1)))
            .thenReturn("Manuell arbeidsgiver 1");
        when(arbeidsgiverHistorikkinnslag.lagTekstForArbeidsgiver(arbeidsgiver, List.of(overstyring2)))
            .thenReturn("Manuell arbeidsgiver 2");
        var periode = new RefusjonOverstyrtPeriode(FOM, Tid.TIDENES_ENDE, REFUSJON_PR_MND, null);
        var oppdatering = new OppdaterBeregningsgrunnlagResultat(null, null, null, null, List.of(),
            new OverstyrtRefusjonEndring(List.of(
                new RefusjonOverstyrtAndelEndring(arbeidsgiver, ARBEIDSFORHOLD_REF_1, List.of(periode)),
                new RefusjonOverstyrtAndelEndring(arbeidsgiver, ARBEIDSFORHOLD_REF_2, List.of(periode)))));

        tjeneste.lagHistorikk(BEHANDLING_REFERANSE, oppdatering, "Begrunnelse");

        var captor = ArgumentCaptor.forClass(Historikkinnslag.class);
        verify(historikkinnslagRepository).lagre(captor.capture());
        assertThat(captor.getValue().getLinjer().stream().map(HistorikkinnslagLinje::getTekst)).containsExactly(
            "__Manuell arbeidsgiver 1 - arbeidsforhold ..." + sisteFireTegn(ARBEIDSFORHOLD_REF_1) + "__.",
            "Refusjon gjelder fra __01.01.2024__ med __12 500 kr__ per måned.",
            "__Manuell arbeidsgiver 2 - arbeidsforhold ..." + sisteFireTegn(ARBEIDSFORHOLD_REF_2) + "__.",
            "Refusjon gjelder fra __01.01.2024__ med __12 500 kr__ per måned.",
            "Begrunnelse.");
    }

    @Test
    void utelater_til_dato_for_åpne_perioder() {
        var periode = new RefusjonOverstyrtPeriode(FOM, Tid.TIDENES_ENDE, REFUSJON_PR_MND, null);
        var andel = new RefusjonOverstyrtAndelEndring(arbeidsgiver1, ARBEIDSFORHOLD_REF_1, List.of(periode));
        var oppdatering = new OppdaterBeregningsgrunnlagResultat(null, null, null, null, List.of(),
            new OverstyrtRefusjonEndring(List.of(andel)));
        when(inntektArbeidYtelseTjeneste.hentGrunnlag(anyLong()))
            .thenReturn(InntektArbeidYtelseGrunnlagBuilder.nytt().build());

        tjeneste.lagHistorikk(BEHANDLING_REFERANSE, oppdatering, "Begrunnelse");

        var captor = ArgumentCaptor.forClass(Historikkinnslag.class);
        verify(historikkinnslagRepository).lagre(captor.capture());
        assertThat(captor.getValue().getLinjer().stream().map(HistorikkinnslagLinje::getTekst)).containsExactly(
            "__Arbeidsgiver 1 (889640782) - arbeidsforhold ..." + sisteFireTegn(ARBEIDSFORHOLD_REF_1) + "__.",
            "Refusjon gjelder fra __01.01.2024__ med __12 500 kr__ per måned.",
            "Begrunnelse.");
    }

    @Test
    void lagrer_ikke_historikk_uten_overstyringsendringer() {
        var utenEndring = new OppdaterBeregningsgrunnlagResultat(null, null, null, null, List.of(), null);
        var tomEndringsliste = new OppdaterBeregningsgrunnlagResultat(null, null, null, null, List.of(),
            new OverstyrtRefusjonEndring(List.of()));

        tjeneste.lagHistorikk(BEHANDLING_REFERANSE, utenEndring, "Begrunnelse");
        tjeneste.lagHistorikk(BEHANDLING_REFERANSE, tomEndringsliste, "Begrunnelse");

        verifyNoInteractions(historikkinnslagRepository, inntektArbeidYtelseTjeneste, arbeidsgiverHistorikkinnslag);
    }

    private Arbeidsgiver lagArbeidsgiver(String orgnr, String navn) {
        var arbeidsgiver = Arbeidsgiver.virksomhet(orgnr);
        when(arbeidsgiverHistorikkinnslag.lagTekstForArbeidsgiver(eq(arbeidsgiver), anyList()))
            .thenReturn(navn + " (" + orgnr + ")");
        return arbeidsgiver;
    }

    private String sisteFireTegn(InternArbeidsforholdRef ref) {
        var referanse = ref.getReferanse();
        return referanse.substring(referanse.length() - 4);
    }
}
