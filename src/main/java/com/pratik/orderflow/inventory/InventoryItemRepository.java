package com.pratik.orderflow.inventory;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InventoryItemRepository extends JpaRepository<InventoryItemEntity, String> {

    /** SELECT ... FOR UPDATE: other transactions wait until this one commits or rolls back. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from InventoryItemEntity i where i.sku = :sku")
    Optional<InventoryItemEntity> findBySkuForUpdate(@Param("sku") String sku);
}
