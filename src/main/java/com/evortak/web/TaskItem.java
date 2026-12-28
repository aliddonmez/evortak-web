package com.evortak.web;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.List;

@Entity
public class TaskItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false)
    private House house;
    @Column(nullable = false)
    private String title;
    @Column(nullable = false)
    private LocalDate dueDate;
    @ManyToOne
    private AppUser plannedAssignee;
    @ManyToOne
    private AppUser completedBy;
    @ManyToOne
    private AppUser nextAssignee;
    private boolean completed;
    private boolean nextRoundCreated;
    private int rotationOrder;
    @Version
    private long version;

    protected TaskItem() {}

    TaskItem(House house, String title, LocalDate date, AppUser planned, int index) {
        this.house = house;
        this.title = HouseService.required(title);
        dueDate = validDate(date);
        plannedAssignee = planned;
        rotationOrder = index;
    }

    void complete(AppUser actor, List<AppUser> members) {
        if (completed) return;
        completedBy = actor;
        completed = true;
        int planned = members.indexOf(plannedAssignee);
        rotationOrder = planned < 0 ? successorIndex(members) : (planned + 1) % members.size();
        nextAssignee = members.get(rotationOrder);
    }

    private int successorIndex(List<AppUser> members) {
        if (plannedAssignee == null) return 0;
        for (int i = 0; i < members.size(); i++) {
            if (members.get(i).getId() > plannedAssignee.getId()) return i;
        }
        return 0;
    }

    AppUser next(List<AppUser> members) {
        return members.contains(nextAssignee) ? nextAssignee : members.get(successorIndex(members));
    }

    TaskItem createNextRound(LocalDate date, List<AppUser> members) {
        if (!completed) throw new IllegalArgumentException("Önce mevcut turu tamamlayın.");
        AppUser assignee = next(members);
        TaskItem round = new TaskItem(house, title, date, assignee, members.indexOf(assignee));
        nextRoundCreated = true;
        return round;
    }

    void transferToSuccessor(List<AppUser> remaining) {
        rotationOrder = successorIndex(remaining);
        plannedAssignee = remaining.isEmpty() ? null : remaining.get(rotationOrder);
    }

    void undo(int plannedIndex) {
        if (!completed) return;
        completedBy = null;
        nextAssignee = null;
        completed = false;
        rotationOrder = plannedIndex;
    }

    private static LocalDate validDate(LocalDate date) {
        if (date == null) throw new IllegalArgumentException("Görev tarihi gereklidir.");
        if (date.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Görev tarihi bugünden önce olamaz.");
        }
        return date;
    }

    void edit(String title, LocalDate date) {
        LocalDate checked = validDate(date == null ? dueDate : date);
        this.title = HouseService.required(title);
        dueDate = checked;
    }

    void postpone(LocalDate date) {
        validDate(date);
        if (completed || !date.isAfter(dueDate)) {
            throw new IllegalArgumentException("Açık görev için daha ileri bir tarih seçin.");
        }
        dueDate = date;
    }

    public Long getId() { return id; }
    public House getHouse() { return house; }
    public String getTitle() { return title; }
    public LocalDate getDueDate() { return dueDate; }
    public AppUser getPlannedAssignee() { return plannedAssignee; }
    public AppUser getCompletedBy() { return completedBy; }
    public boolean isCompleted() { return completed; }
    public boolean isNextRoundCreated() { return nextRoundCreated; }
    public int getRotationOrder() { return rotationOrder; }
    public long getVersion() { return version; }
}
