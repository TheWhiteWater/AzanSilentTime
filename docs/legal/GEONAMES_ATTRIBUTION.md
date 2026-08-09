# GeoNames city index attribution

Azan Silent Time includes a transformed offline city index derived from the GeoNames geographical database.

- **Source:** [GeoNames Gazetteer Data](https://www.geonames.org/)
- **Export:** `cities5000.zip`, with `countryInfo.txt` and `admin1CodesASCII.txt`
- **Downloaded:** 2026-08-09 UTC
- **License:** [Creative Commons Attribution 4.0 International](https://creativecommons.org/licenses/by/4.0/)
- **GeoNames notice:** The data is provided “as is” without warranty or representation of accuracy, timeliness, or completeness.

## Transformation

`scripts/generate-city-index.py` retains only:

- city name and ASCII name;
- first-level administrative area and country name;
- WGS84 latitude/longitude;
- IANA timezone;
- population for local ranking.

The generated `src/app/main/assets/cities-v1.tsv` contains 69,580 rows. Runtime search is entirely local and sends no search text or location data to GeoNames.

## Snapshot checksums

| File | SHA-256 |
|---|---|
| `cities5000.zip` | `c7c8fcdaeae96041fb8bc534c258b717088d0726570b85091c464758d96a8292` |
| `countryInfo.txt` | `93bafc525813f22e4711ff9ed6d626343094ce48c26388dc7c49189b3d7d5512` |
| `admin1CodesASCII.txt` | `34784457b76b988a669dff7c3e4b104e4902c0875643cff019281ac79dfa2992` |
| generated `cities-v1.tsv` | `4a1f9386f1da1424c981c2cb712e4ef692cf021d0476ceee583bd688cc41d654` |
