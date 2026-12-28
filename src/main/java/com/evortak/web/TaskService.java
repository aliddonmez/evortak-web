package com.evortak.web;

import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class TaskService {
    private final TaskItemRepository tasks;
    private final HouseService houses;

    public TaskService(TaskItemRepository tasks, HouseService houses) {
        this.tasks = tasks;
        this.houses = houses;
    }

    public record Board(List<AppUser> members, List<TaskItem> tasks) {
        public AppUser next(TaskItem task) {
            return task.next(members);
        }
    }

    @Transactional(readOnly = true)
    public Board board(String email, Long id) {
        House house = houses.member(email).getHouse();
        return new Board(houses.members(house), id == null
                ? tasks.findByHouseOrderByCompletedAscDueDateAsc(house)
                : List.of(tasks.findByIdAndHouse(id, house).orElseThrow(HouseService::denied)));
    }

    public void create(String email, String title, LocalDate date, Long assignee) {
        House house = houses.lockMember(email).getHouse();
        List<AppUser> members = houses.members(house);
        AppUser planned = members.stream().filter(u -> u.getId().equals(assignee))
                .findFirst().orElseThrow(HouseService::denied);
        tasks.save(new TaskItem(house, title, date, planned, members.indexOf(planned)));
    }

    private TaskItem lock(Long id, AppUser actor) {
        return tasks.findLockedByIdAndHouse(id, actor.getHouse()).orElseThrow(HouseService::denied);
    }

    public void complete(String email, Long id) {
        AppUser actor = houses.lockMember(email);
        TaskItem task = lock(id, actor);
        task.complete(actor, houses.members(actor.getHouse()));
    }

    public void nextRound(String email, Long id, LocalDate date) {
        AppUser actor = houses.lockMember(email);
        TaskItem task = lock(id, actor);
        if (task.isNextRoundCreated()) return;
        tasks.save(task.createNextRound(date, houses.members(actor.getHouse())));
    }

    public void postpone(String email, Long id, LocalDate date) {
        lock(id, houses.lockMember(email)).postpone(date);
    }

    public void undo(String email, Long id) {
        AppUser actor = houses.lockMember(email);
        TaskItem task = lock(id, actor);
        if (!task.isCompleted()) return;
        List<AppUser> members = houses.members(actor.getHouse());
        if (!members.contains(task.getPlannedAssignee())) task.transferToSuccessor(members);
        task.undo(members.indexOf(task.getPlannedAssignee()));
    }

    public void edit(String email, Long id, String title, LocalDate dueDate) {
        lock(id, houses.lockMember(email)).edit(title, dueDate);
    }

    public void delete(String email, Long id) {
        tasks.delete(lock(id, houses.lockMember(email)));
    }
}
