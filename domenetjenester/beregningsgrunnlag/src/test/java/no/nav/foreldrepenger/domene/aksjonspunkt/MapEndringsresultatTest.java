package no.nav.foreldrepenger.domene.aksjonspunkt;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import no.nav.foreldrepenger.behandlingslager.virksomhet.Arbeidsgiver;
import no.nav.foreldrepenger.domene.modell.kodeverk.RefusjonUtfallÅrsak;
import no.nav.foreldrepenger.domene.typer.AktørId;
import no.nav.foreldrepenger.domene.typer.InternArbeidsforholdRef;
import no.nav.foreldrepenger.kalkulus.kontrakt.response.håndtering.Endringer;
import no.nav.foreldrepenger.kalkulus.kontrakt.response.håndtering.OppdateringRespons;
import no.nav.foreldrepenger.kalkulus.kontrakt.response.håndtering.OverstyrtRefusjonEndringDto;
import no.nav.foreldrepenger.kalkulus.kontrakt.response.håndtering.RefusjonOverstyrtAndelEndringDto;

class MapEndringsresultatTest {

    @Test
    void skal_mappe_overstyrt_refusjon_endring() {
        var arbeidsforholdId = "7e4f9bd9-41aa-4ca0-851a-254b4d83bbd7";
        var refusjonForVirksomhet = new RefusjonOverstyrtAndelEndringDto(
            "999999999",
            arbeidsforholdId,
            List.of(new RefusjonOverstyrtAndelEndringDto.RefusjonOverstyrtPeriodeDto(
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 30), new BigDecimal("12500.50"),
                no.nav.folketrygdloven.kalkulus.kodeverk.RefusjonUtfallÅrsak.IKKE_INNENFOR_FRIST)));
        var refusjonForPerson = new RefusjonOverstyrtAndelEndringDto(
            "1234567890123",
            null,
            List.of(
                new RefusjonOverstyrtAndelEndringDto.RefusjonOverstyrtPeriodeDto(
                    LocalDate.of(2026, 7, 1), LocalDate.of(2026, 9, 30), new BigDecimal("9500.25"),
                    no.nav.folketrygdloven.kalkulus.kodeverk.RefusjonUtfallÅrsak.UTMELDT),
                new RefusjonOverstyrtAndelEndringDto.RefusjonOverstyrtPeriodeDto(
                    LocalDate.of(2026, 10, 1), LocalDate.of(2026, 12, 31), new BigDecimal("12000.00"), null)));
        var respons = new OppdateringRespons(
            Endringer.ny().medOverstyrtRefusjonEndringDto(
                new OverstyrtRefusjonEndringDto(List.of(refusjonForVirksomhet, refusjonForPerson))).build(),
            UUID.randomUUID());

        var resultat = MapEndringsresultat.mapFraOppdateringRespons(respons);

        assertThat(resultat.getOverstyrtRefusjonEndring()).contains(
            new OverstyrtRefusjonEndring(List.of(
                new OverstyrtRefusjonEndring.RefusjonOverstyrtAndelEndring(
                    Arbeidsgiver.virksomhet("999999999"),
                    InternArbeidsforholdRef.ref(arbeidsforholdId),
                    List.of(new OverstyrtRefusjonEndring.RefusjonOverstyrtPeriode(
                        LocalDate.parse("2026-01-01"), LocalDate.parse("2026-06-30"),
                        new BigDecimal("12500.50"), RefusjonUtfallÅrsak.IKKE_INNENFOR_FRIST))),
                new OverstyrtRefusjonEndring.RefusjonOverstyrtAndelEndring(
                    Arbeidsgiver.person(new AktørId("1234567890123")),
                    InternArbeidsforholdRef.nullRef(),
                    List.of(
                        new OverstyrtRefusjonEndring.RefusjonOverstyrtPeriode(
                            LocalDate.parse("2026-07-01"), LocalDate.parse("2026-09-30"),
                            new BigDecimal("9500.25"), RefusjonUtfallÅrsak.UTMELDT),
                        new OverstyrtRefusjonEndring.RefusjonOverstyrtPeriode(
                            LocalDate.parse("2026-10-01"), LocalDate.parse("2026-12-31"),
                            new BigDecimal("12000.00"), null))))));
    }

    @Test
    void skal_returnere_tom_overstyrt_refusjon_endring_når_responsen_ikke_inneholder_endring() {
        var respons = new OppdateringRespons(Endringer.ny().build(), UUID.randomUUID());

        var resultat = MapEndringsresultat.mapFraOppdateringRespons(respons);

        assertThat(resultat.getOverstyrtRefusjonEndring()).isEmpty();
    }
}
