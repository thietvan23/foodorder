package com.haui.FoodApp.menu.Repository;

import com.haui.FoodApp.menu.entity.Menu;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MenuRepository extends JpaRepository<Menu, Long> {

    List<Menu> findByCategory_Id(Long categoryId);

    List<Menu> findByNameContainingIgnoreCase(String search);

    List<Menu> findByCategory_IdAndNameContainingIgnoreCase(Long categoryId, String search);

    @Query(value = """
            SELECT m.* FROM menus m
            WHERE (:preferred = '' OR concat_ws(' ', m.name, m.description) ~* :preferred)
              AND (NOT :mild OR regexp_replace(concat_ws(' ', m.name, m.description),
                    '\\m(không|ít) cay\\M', '', 'gi') !~* '\\m(cay|ớt|sa tế|spicy)\\M')
            ORDER BY random()
            LIMIT :maxRows
            """, nativeQuery = true)
    List<Menu> findRandomMenus(@Param("mild") boolean mild, @Param("preferred") String preferred,
                               @Param("maxRows") int maxRows);

    // Khi không có từ khóa ưu tiên, cùng truy vấn này lấy các món bán chạy nhất.
    @Query(value = """
            SELECT m.*
            FROM menus m
            LEFT JOIN (
                SELECT i.menu_id, sum(i.quantity) AS sold
                FROM order_items i JOIN orders o ON o.id = i.order_id
                WHERE o.order_status = 'DELIVERED'
                GROUP BY i.menu_id
            ) sales ON sales.menu_id = m.id
            WHERE NOT :mild OR regexp_replace(concat_ws(' ', m.name, m.description),
                '\\m(không|ít) cay\\M', '', 'gi') !~* '\\m(cay|ớt|sa tế|spicy)\\M'
            ORDER BY CASE WHEN concat_ws(' ', m.name, m.description) ~* :preferred THEN 0 ELSE 1 END,
                     coalesce(sales.sold, 0) DESC, m.id
            LIMIT :maxRows
            """, nativeQuery = true)
    List<Menu> findRecommendations(@Param("mild") boolean mild, @Param("preferred") String preferred,
                                   @Param("maxRows") int maxRows);
}
