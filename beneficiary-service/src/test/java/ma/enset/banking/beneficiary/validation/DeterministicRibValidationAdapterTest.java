package ma.enset.banking.beneficiary.validation;

import ma.enset.banking.beneficiary.testsupport.TestRibs;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class DeterministicRibValidationAdapterTest {

    private final DeterministicRibValidationAdapter adapter = new DeterministicRibValidationAdapter();

    @Test
    void acceptsAValidMoroccanRib() {
        String rib = TestRibs.valid("0117800000123456789012");

        RibValidationResult result = adapter.validate(rib);

        assertThat(result.valid()).isTrue();
        assertThat(result.normalizedRib()).isEqualTo(rib);
        assertThat(result.code()).isNull();
    }

    @Test
    void trimsSurroundingWhitespace() {
        String rib = TestRibs.unique(1);

        RibValidationResult result = adapter.validate("  " + rib + "  ");

        assertThat(result.valid()).isTrue();
        assertThat(result.normalizedRib()).isEqualTo(rib);
    }

    @Test
    void rejectsBadChecksum() {
        RibValidationResult result = adapter.validate(TestRibs.withBadChecksum("0117800000123456789012"));

        assertThat(result.valid()).isFalse();
        assertThat(result.code()).isEqualTo("RIB_CHECKSUM");
    }

    @Test
    void rejectsMalformedRib() {
        RibValidationResult result = adapter.validate("12345ABC");

        assertThat(result.valid()).isFalse();
        assertThat(result.code()).isEqualTo("RIB_FORMAT");
    }

    @Test
    void rejectsMissingRib() {
        RibValidationResult result = adapter.validate(null);

        assertThat(result.valid()).isFalse();
        assertThat(result.code()).isEqualTo("RIB_REQUIRED");
    }

    @Test
    void rejectsUnknownBankCode() {
        RibValidationResult result = adapter.validate(TestRibs.valid("0007800000123456789012"));

        assertThat(result.valid()).isFalse();
        assertThat(result.code()).isEqualTo("RIB_UNKNOWN_BANK");
    }
}
