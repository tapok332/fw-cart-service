package kh.karazin.foodwise.cart.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data repository for {@link CartEntity}.
 */
public interface CartJpaRepository extends JpaRepository<CartEntity, UUID> {

    Optional<CartEntity> findByProfileId(UUID profileId);

    @Query("SELECT DISTINCT c FROM CartEntity c JOIN c.items i WHERE i.itemId = :itemId")
    List<CartEntity> findAllContainingItem(@Param("itemId") String itemId);
}
