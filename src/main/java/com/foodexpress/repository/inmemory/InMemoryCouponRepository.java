package com.foodexpress.repository.inmemory;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.foodexpress.data.DemoDataStore;
import com.foodexpress.model.Coupon;
import com.foodexpress.repository.CouponRepository;

import javafx.collections.ObservableList;

/** In-memory coupon storage backed by {@link DemoDataStore}. */
public class InMemoryCouponRepository extends AbstractInMemoryRepository<Coupon>
        implements CouponRepository {

    private final DemoDataStore store;

    public InMemoryCouponRepository(DemoDataStore store) {
        this.store = store;
    }

    @Override
    protected Map<Long, Coupon> entities() {
        return store.coupons();
    }

    @Override
    protected ObservableList<Coupon> entityList() {
        return store.couponList();
    }

    @Override
    protected long idOf(Coupon coupon) {
        return coupon.getId();
    }

    @Override
    public Optional<Coupon> findByCode(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        String needle = code.trim().toUpperCase();
        return stream().filter(coupon -> needle.equals(coupon.getCode())).findFirst();
    }

    @Override
    public List<Coupon> findActive() {
        return filter(Coupon::isUsable);
    }

    @Override
    public ObservableList<Coupon> observableCoupons() {
        return store.couponView();
    }
}
