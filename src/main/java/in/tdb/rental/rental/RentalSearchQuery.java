package in.tdb.rental.rental;

import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
public class RentalSearchQuery {

    private final EntityManager entityManager;

    public RentalSearchQuery(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public List<Rental> findPagePlusOne(RentalSearch search) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<Rental> query = cb.createQuery(Rental.class);
        Root<Rental> rental = query.from(Rental.class);
        Path<LocalDate> startDate = rental.get("startDate");
        Path<LocalDate> endDate = rental.get("endDate");
        Path<Long> id = rental.get("id");

        List<Predicate> where = new ArrayList<>();
        if (search.status() != null) {
            where.add(cb.equal(rental.get("status"), search.status()));
        }
        if (search.phone() != null) {
            where.add(cb.equal(rental.get("customerPhone"), search.phone()));
        }
        if (search.from() != null) {
            where.add(cb.greaterThanOrEqualTo(endDate, search.from()));
            where.add(cb.greaterThanOrEqualTo(startDate, earliestStartStillOverlapping(search.from())));
        }
        if (search.to() != null) {
            where.add(cb.lessThanOrEqualTo(startDate, search.to()));
        }
        if (search.after() != null) {
            LocalDate afterStart = search.after().startDate();
            where.add(cb.or(
                    cb.greaterThan(startDate, afterStart),
                    cb.and(cb.equal(startDate, afterStart), cb.greaterThan(id, search.after().id()))));
        }

        query.select(rental).where(where.toArray(Predicate[]::new)).orderBy(cb.asc(startDate), cb.asc(id));
        return entityManager.createQuery(query).setMaxResults(search.size() + 1).getResultList();
    }

    private static LocalDate earliestStartStillOverlapping(LocalDate from) {
        return from.minusDays(Rental.MAX_RENTAL_DAYS - 1L);
    }
}
