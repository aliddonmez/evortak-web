package com.evortak.web;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class ShoppingService {
    private final ShoppingItemRepository items;
    private final HouseService houses;

    public ShoppingService(ShoppingItemRepository items, HouseService houses) {
        this.items = items;
        this.houses = houses;
    }

    @Transactional(readOnly = true)
    public List<ShoppingItem> list(String email) {
        return items.findByHouseOrderByPurchasedAscUpdatedAtDesc(houses.member(email).getHouse());
    }

    public void add(String email, String name, String quantity) {
        AppUser user = houses.lockMember(email);
        items.save(new ShoppingItem(user.getHouse(), HouseService.required(name),
                HouseService.required(quantity), user));
    }

    public void mark(String email, Long id, boolean purchased) {
        findForUpdate(email, id).setPurchased(purchased);
    }

    private ShoppingItem findForUpdate(String email, Long id) {
        return items.findByIdAndHouse(id, houses.lockMember(email).getHouse())
                .orElseThrow(HouseService::denied);
    }

    public void edit(String email, Long id, String name, String quantity) {
        findForUpdate(email, id).edit(name, quantity);
    }

    public void delete(String email, Long id) {
        items.delete(findForUpdate(email, id));
    }
}
