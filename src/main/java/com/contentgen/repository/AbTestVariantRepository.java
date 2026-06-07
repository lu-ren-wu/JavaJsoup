package com.contentgen.repository;

import com.contentgen.entity.AbTestVariant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface AbTestVariantRepository extends JpaRepository<AbTestVariant, Long> {
    List<AbTestVariant> findByTestId(String testId);

    @Modifying
    @Query("UPDATE AbTestVariant v SET v.views = v.views + :views, " +
           "v.likes = v.likes + :likes, v.comments = v.comments + :comments, " +
           "v.revenue = v.revenue + :revenue, v.lastUpdate = CURRENT_TIMESTAMP " +
           "WHERE v.testId = :testId AND v.variantIndex = :variantIndex")
    int incrementStats(@Param("testId") String testId,
                       @Param("variantIndex") int variantIndex,
                       @Param("views") int views,
                       @Param("likes") int likes,
                       @Param("comments") int comments,
                       @Param("revenue") double revenue);
}
