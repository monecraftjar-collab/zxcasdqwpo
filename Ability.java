package com.darger;

public enum Ability {
    PUNCH("Усиленный удар", "Используйте ???", 0, 2),
    BREAK("Удар ломания", "Убить враждебных мобов", 25, 5),
    TELEPORT("Телепорт", "Пройти блоков в Незере", 100, 2),
    FLIGHT("Полет (пассивная)", "Выжить после прыжка с 15+ блоков", 1, 0),
    INVULNERABLE("Неуязвимость", "Получить урона", 100, 30),
    SERIOUS("Серьезный удар", "Сломать блоков", 200, 10),
    GAZE("Пылающий взгляд", "Убить мобов в Незере", 3, 15),
    WOLF("Превращение в волка", "Приручить волка", 1, 3),
    BYE("Bye Bye", "Победить Дракона или Иссушителя", 1, 300),
    TNT("ТНТ-хаос", "Взорвать TNT", 5, 12);

    public final String title;
    public final String quest;
    public final int goal;
    public final int cooldown;

    Ability(String title, String quest, int goal, int cooldown) {
        this.title = title;
        this.quest = quest;
        this.goal = goal;
        this.cooldown = cooldown;
    }
}
