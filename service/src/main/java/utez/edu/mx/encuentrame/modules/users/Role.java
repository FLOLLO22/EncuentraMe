package utez.edu.mx.encuentrame.modules.users;

public enum Role {
    USER, MODERATOR, ADMIN;

    public boolean canModerate() {
        return this == MODERATOR || this == ADMIN;
    }
}
