package dev.southside.utils.notebot;

import java.util.List;

// 移植自 packageClient（CC0）的 NBS 歌曲数据。
public record NbsSong(List<Note> notes, float tempo) {
    public NbsSong {
        notes = List.copyOf(notes);
    }

    public record Note(int tick, int instrument, int pitch) {
        public int key() {
            return instrument << 8 | pitch;
        }
    }
}
