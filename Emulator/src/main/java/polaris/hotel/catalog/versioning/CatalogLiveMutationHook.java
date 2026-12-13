package polaris.hotel.catalog.versioning;

@FunctionalInterface
public interface CatalogLiveMutationHook {
    CatalogLiveMutationHook NO_OP = _ -> {};

    void afterCommit(CatalogChangeEntry change);
}
