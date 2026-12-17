package io.github.ew2266.battlemap.rules.path;

/** A block position on the movement grid: the block the creature's FEET occupy (it stands on the block below). */
public record Cell(int x, int y, int z) {
    public Cell offset(int dx, int dy, int dz) {
        return new Cell(x + dx, y + dy, z + dz);
    }
}
