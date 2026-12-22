# BloodBridge data structures and algorithms

The database remains the source of truth. In particular, database unique
constraints on donor users and donor-request connections back up the
in-memory `HashSet` checks.

## ArrayList — donor candidates and match results

`DonorMatcher.match` receives an `ArrayList<Donor>`, builds an eligible
candidate list, sorts it, and returns an `ArrayList<MatchResult>`. Donor
candidates are enriched with transient display/location/contact fields from
their profile; `MatchResult` deliberately omits phone and email.

Building the candidate/result lists is O(n) time and O(n) space.

## HashMap — donor blood-group buckets

`DonorMatcher` groups candidates in a `HashMap<String, List<Donor>>` keyed by
blood group. It looks up the recipient's compatible donor groups from
`BloodCompatibilityService` and only visits those buckets. Average grouping
and bucket lookup are O(n) time and O(n) space.

## HashSet — compatible donors and phone deduplication

After ranking, `DonorMatcher` uses separate `HashSet`s to suppress duplicate
donor IDs and normalized phone numbers. This preserves the best-ranked
candidate for a duplicated ID/phone. Hash insertion and lookup are O(1)
average time; the sets use O(n) space.

## Compatibility matrix — red-cell matching

`BloodCompatibilityService` stores the red-cell donor-to-recipient matrix and
derives the inverse recipient-to-compatible-donor lookup. Both `canDonate` and
`compatibleDonorGroups` use constant-time map/set lookups. The fixed matrix
uses O(1) space relative to the application dataset.

## Sorting — donor match ranking

The eligible candidates are sorted by exact blood-group match, known distance
ascending, same locality, same city, availability, then oldest last-donation
date. Sorting costs O(n log n) time and O(n) space for the candidate and result
lists. Ineligible, unavailable, inactive, or non-consenting donors are excluded
before results are returned.

## Distance radius matching

When both a request and donor have coordinates, `DonorMatcher` uses the
haversine distance to exclude donors outside the request radius and ranks
remaining candidates by exact blood-group match, distance, then the existing
location and donation-date ordering. Candidates missing coordinates remain
eligible with an unknown distance and rank after known distances. Match results
return distance rounded to one decimal place, never donor coordinates.

## PriorityQueue — request priority

`RequestPriorityQueue` orders requests by urgency (critical, urgent, normal)
and then oldest `created_at`. Admin request lists and the public top-six
urgent-request list use this queue. Insertion/removal costs O(log n); producing
an ordered snapshot costs O(n log n) time and O(n) additional space.

## Searching — filters and lookups

`MatchingService` scans active/available donors before DSA filtering. Admin
donor, request, and audit-log lists apply filters, priority ordering, and
pagination in database queries so the API does not materialize entire tables in
memory. Donor-registration and request/donor-connection uniqueness are enforced
by database unique indexes, with those indexes remaining authoritative under
concurrent requests.
