package com.journey.ancillary.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.journey.airlinejourney.domain.journeyevent.ProductType;

import org.junit.jupiter.api.Test;

/**
 * Both materialized views cross-join a hard-coded product-type list, so a constant added to
 * {@link ProductType} would silently never appear in either. This test is the tripwire: adding an
 * enum constant fails here until every migration's list is updated to match.
 *
 * <p>It scans every migration rather than a named one. The bucket's list has already moved once,
 * when V4 rebuilt the view, and a tripwire pointed at a dropped view is worse than none — it keeps
 * passing.
 */
class ProductTypeCoverageTest {

	private static final Path MIGRATIONS = Path.of("src/main/resources/db/migration");

	private static final Pattern PRODUCT_TYPES_ARRAY =
			Pattern.compile("unnest\\(ARRAY\\[(.*?)\\]\\)\\s+AS\\s+product_type", Pattern.DOTALL);

	private static final Pattern QUOTED = Pattern.compile("'([A-Z_]+)'");

	@Test
	void everyViewListsExactlyTheProductTypesTheEnumDefines() throws IOException {
		List<DeclaredList> declared = productTypeListsInMigrations();

		assertTrue(declared.size() >= 2,
				() -> "expected a product-type list for both the bucket and the outcome view, found "
						+ declared.size());

		Set<String> inEnum = Arrays.stream(ProductType.values())
				.map(Enum::name)
				.collect(Collectors.toCollection(LinkedHashSet::new));

		for (DeclaredList list : declared) {
			assertEquals(inEnum, list.values(),
					() -> "the product_types list in " + list.file() + " and the ProductType enum have "
							+ "drifted apart; update the ARRAY[...] literal");
		}
	}

	@Test
	void theBucketAndTheOutcomeViewUseTheSameList() throws IOException {
		// The bucket joins to the outcome view per product type. A type present in one and absent
		// from the other leaves bucket rows with no outcome behind them, and the counters then
		// stop adding up to the bookings they describe.
		Set<Set<String>> distinct = productTypeListsInMigrations().stream()
				.map(DeclaredList::values)
				.collect(Collectors.toSet());

		assertEquals(1, distinct.size(),
				() -> "the views disagree about which product types exist: " + distinct);
	}

	@Test
	void theCalculatorAgreesWithTheViews() throws IOException {
		// The calculator iterates ProductType.values() directly, so proving the views match the
		// enum also proves they match the calculator — the parity tests depend on this holding.
		List<String> inEnum = Arrays.stream(ProductType.values()).map(Enum::name).toList();

		for (DeclaredList list : productTypeListsInMigrations()) {
			assertTrue(list.values().containsAll(inEnum),
					() -> list.file() + " is missing product types the calculator will emit");
		}
	}

	private List<DeclaredList> productTypeListsInMigrations() throws IOException {
		List<DeclaredList> declared = new ArrayList<>();
		try (Stream<Path> migrations = Files.list(MIGRATIONS)) {
			for (Path migration : migrations.sorted().toList()) {
				String sql = Files.readString(migration);
				Matcher array = PRODUCT_TYPES_ARRAY.matcher(sql);
				while (array.find()) {
					Set<String> values = new LinkedHashSet<>();
					Matcher quoted = QUOTED.matcher(array.group(1));
					while (quoted.find()) {
						values.add(quoted.group(1));
					}
					declared.add(new DeclaredList(migration.getFileName().toString(), values));
				}
			}
		}
		return declared;
	}

	private record DeclaredList(String file, Set<String> values) {
	}
}
