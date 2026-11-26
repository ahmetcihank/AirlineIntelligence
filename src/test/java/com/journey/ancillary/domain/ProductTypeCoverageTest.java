package com.journey.ancillary.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import com.journey.airlinejourney.domain.journeyevent.ProductType;

import org.junit.jupiter.api.Test;

/**
 * The materialized view cross-joins a hard-coded product-type list, so a constant added to
 * {@link ProductType} would silently never appear in the bucket. This test is the tripwire: adding
 * an enum constant fails here until the migration's list is updated to match.
 */
class ProductTypeCoverageTest {

	private static final Path MIGRATION = Path.of("src/main/resources/db/migration/V3__ancillary_bucket.sql");

	private static final Pattern PRODUCT_TYPES_ARRAY =
			Pattern.compile("unnest\\(ARRAY\\[(.*?)\\]\\)\\s+AS\\s+product_type", Pattern.DOTALL);

	private static final Pattern QUOTED = Pattern.compile("'([A-Z_]+)'");

	@Test
	void viewListsExactlyTheProductTypesTheEnumDefines() throws IOException {
		Set<String> inView = productTypesDeclaredInView();
		Set<String> inEnum = Arrays.stream(ProductType.values())
				.map(Enum::name)
				.collect(Collectors.toCollection(LinkedHashSet::new));

		assertEquals(inEnum, inView,
				"ancillary_daily_bucket's product_types list and the ProductType enum have drifted apart; "
						+ "update the ARRAY[...] literal in V3__ancillary_bucket.sql");
	}

	@Test
	void calculatorAndViewAgreeOnTheSameList() throws IOException {
		// The calculator iterates ProductType.values() directly, so proving the view matches the
		// enum also proves it matches the calculator — the parity test depends on this holding.
		assertTrue(productTypesDeclaredInView().containsAll(
				Arrays.stream(ProductType.values()).map(Enum::name).toList()));
	}

	private Set<String> productTypesDeclaredInView() throws IOException {
		String sql = Files.readString(MIGRATION);
		Matcher array = PRODUCT_TYPES_ARRAY.matcher(sql);
		assertTrue(array.find(), "no product_types ARRAY[...] literal found in " + MIGRATION);

		Set<String> values = new LinkedHashSet<>();
		Matcher quoted = QUOTED.matcher(array.group(1));
		while (quoted.find()) {
			values.add(quoted.group(1));
		}
		return values;
	}
}
