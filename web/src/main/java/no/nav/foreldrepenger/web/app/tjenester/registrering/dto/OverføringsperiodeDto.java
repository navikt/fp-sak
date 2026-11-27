package no.nav.foreldrepenger.web.app.tjenester.registrering.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import no.nav.foreldrepenger.behandlingslager.behandling.ytelsefordeling.årsak.OverføringÅrsak;
import no.nav.foreldrepenger.validering.ValidKodeverk;
import tools.jackson.databind.annotation.JsonDeserialize;

public class OverføringsperiodeDto {

    @NotNull
    private LocalDate periodeFom;

    @NotNull
    private LocalDate periodeTom;

    @NotNull
    @ValidKodeverk
    private OverføringÅrsak overforingArsak;

    private boolean skalGraderes;

    @DecimalMax("100.00")
    @DecimalMin("0.00")
    @Digits(integer = 3, fraction = 2)
    @JsonDeserialize(using = GraderingDto.BigDecimalDeserializer.class)
    private BigDecimal prosentandelArbeid;

    @Pattern(regexp = "[\\d]{9}|[\\d]{11}")
    private String arbeidsgiverIdentifikator;

    private boolean erArbeidstaker;
    private boolean erFrilanser;
    private boolean erSelvstNæringsdrivende;

    @AssertTrue(message = "Gradering av overført kvote krever overføring pga sykdom eller innleggelse, arbeidsprosent og aktivitet")
    private boolean isGyldigGradering() {
        if (!skalGraderes) {
            return true;
        }
        return overforingArsak != null && overforingArsak.kanGraderes() && prosentandelArbeid != null
            && (erArbeidstaker || erFrilanser || erSelvstNæringsdrivende);
    }

    public LocalDate getPeriodeFom() {
        return periodeFom;
    }

    public void setPeriodeFom(LocalDate periodeFom) {
        this.periodeFom = periodeFom;
    }

    public LocalDate getPeriodeTom() {
        return periodeTom;
    }

    public void setPeriodeTom(LocalDate periodeTom) {
        this.periodeTom = periodeTom;
    }

    public OverføringÅrsak getOverforingArsak() {
        return overforingArsak;
    }

    public void setOverforingArsak(OverføringÅrsak overforingArsak) {
        this.overforingArsak = overforingArsak;
    }

    public boolean isSkalGraderes() {
        return skalGraderes;
    }

    public void setSkalGraderes(boolean skalGraderes) {
        this.skalGraderes = skalGraderes;
    }

    public BigDecimal getProsentandelArbeid() {
        return prosentandelArbeid;
    }

    public void setProsentandelArbeid(BigDecimal prosentandelArbeid) {
        this.prosentandelArbeid = prosentandelArbeid;
    }

    public String getArbeidsgiverIdentifikator() {
        return arbeidsgiverIdentifikator;
    }

    public void setArbeidsgiverIdentifikator(String arbeidsgiverIdentifikator) {
        this.arbeidsgiverIdentifikator = arbeidsgiverIdentifikator;
    }

    public boolean isErArbeidstaker() {
        return erArbeidstaker;
    }

    public void setErArbeidstaker(boolean erArbeidstaker) {
        this.erArbeidstaker = erArbeidstaker;
    }

    public boolean isErFrilanser() {
        return erFrilanser;
    }

    public void setErFrilanser(boolean erFrilanser) {
        this.erFrilanser = erFrilanser;
    }

    public boolean isErSelvstNæringsdrivende() {
        return erSelvstNæringsdrivende;
    }

    public void setErSelvstNæringsdrivende(boolean erSelvstNæringsdrivende) {
        this.erSelvstNæringsdrivende = erSelvstNæringsdrivende;
    }
}
