package polaris.hotel.catalog.versioning;

@FunctionalInterface
public interface CatalogLiveMutationPrecondition {
    CatalogLiveMutationPrecondition NONE = _ -> {};

    void validate(CatalogVersionSnapshot liveSnapshot);
}
