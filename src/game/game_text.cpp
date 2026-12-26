// The game's text in another language. Every message is in one table in the ROM (a count, an offset an entry, each a
// length and its bytes), which two functions load by its address: us.toml's hooks there give them another one's. The
// message font's hook, at each letter, writes the letters the font lacks into the font the game has loaded.
//
// The translation is a file beside the program, assets/game_text.bin, which no build of the repo has: it is made from
// the game's own text, so it never goes in git. "MPTX", then big-endian: how many letters, the table's size; a letter's
// code, its width and its picture (12 rows of 10 texels, 4 bits each) for each; the table, as the ROM has it; how many
// words, each with its lengths and bytes in ASCII and in the message font's codes, and the width of a board prompt's
// window for it; and the big accented letters: how many, the code of each, how many of them have another picture than
// the game's, and those, each its index and its 16x20 texels.
//
// The words are those the game keeps in its code as Shift JIS (a minigame's START in big letters, the prompts at a
// board's foot) and turns into the font's codes with func_8008D4DC_8E0DC: mp_game_word finds each one, and
// mp_game_word_end writes the translation over what the function wrote. A prompt keeps its first two letters, the button
// and the dots.
//
// The big letters (a minigame's title) with accents are one sheet of pictures, file 0x41 of directory 0, which has those
// French and German use, and a table of their codes in the game's code. A code that isn't in it draws a picture past the
// sheet's end, which stops the game. mp_game_big_letters changes the sheet as the game loads it.

#include <atomic>
#include <cstdio>
#include <cstring>
#include <fstream>
#include <iterator>
#include <string>
#include <unordered_map>
#include <vector>

#include "librecomp/game.hpp"
#include "util/file.h"

#include "game_text.h"

static constexpr uint32_t original_table = 0x1142DD0;
static constexpr gpr widths = (gpr)(int32_t)0x800CD888;
static constexpr size_t letter_bytes = 60;
static constexpr size_t letter_record = 2 + letter_bytes;
static constexpr int first_letter = 0x30;

static std::atomic<bool> enabled = true;
static std::vector<uint8_t> letters;

struct Word {
    std::vector<uint8_t> text;
    uint8_t window;
};
static std::unordered_map<std::string, Word> words;

// The board's prompts in English: 19 of a pointer to its text and its window's width.
static constexpr gpr prompts = (gpr)(int32_t)0x800CBE90;
static constexpr int prompt_count = 19;

static uint32_t table = original_table;

static constexpr gpr big_table = (gpr)(int32_t)0x800CD014;
static constexpr int big_sheet = 0x41;
static constexpr size_t big_texels = 16 * 20;
static constexpr size_t big_record = 1 + big_texels;
static std::vector<uint8_t> big_codes;
static std::vector<uint8_t> big_letters;

static uint32_t read_u32(const std::vector<uint8_t>& data, size_t at) {
    return (uint32_t)data[at] << 24 | data[at + 1] << 16 | data[at + 2] << 8 | data[at + 3];
}

// Puts the file's table after the ROM's end, once a run.
static void load() {
    static bool loaded = false;
    if (loaded) {
        return;
    }
    loaded = true;
    std::ifstream file(recompui::file::get_asset_path("game_text.bin"), std::ios::binary);
    std::vector<uint8_t> data{ std::istreambuf_iterator<char>(file), std::istreambuf_iterator<char>() };
    if (data.size() < 12 || memcmp(data.data(), "MPTX", 4) != 0) {
        return;
    }
    size_t count = read_u32(data, 4);
    size_t size = read_u32(data, 8);
    if (count > 256 || data.size() < 12 + count * letter_record + size + 4) {
        fprintf(stderr, "game_text.bin is cut short\n");
        return;
    }
    auto text = data.begin() + 12 + count * letter_record;
    letters.assign(data.begin() + 12, text);
    std::span<const uint8_t> original = recomp::get_rom();
    std::vector<uint8_t> rom(original.begin(), original.end());
    rom.resize((rom.size() + 15) & ~(size_t)15);
    table = (uint32_t)rom.size();
    rom.insert(rom.end(), text, text + size);
    rom.resize(rom.size() + 64); // the game reads past an entry's end
    recomp::set_rom_contents(std::move(rom));
    size_t at = 12 + count * letter_record + size;
    size_t word_count = read_u32(data, at);
    at += 4;
    for (size_t i = 0; i < word_count && at < data.size(); i++) {
        size_t length = data[at];
        size_t to = at + 1 + length;
        if (to >= data.size() || to + data[to] + 2 > data.size()) {
            break;
        }
        std::string word(data.begin() + at + 1, data.begin() + to);
        at = to + 1 + data[to] + 1;
        words[word] = { { data.begin() + to + 1, data.begin() + at - 1 }, data[at - 1] };
    }
    if (at < data.size() && at + 1 + data[at] < data.size()) {
        big_codes.assign(data.begin() + at + 1, data.begin() + at + 1 + data[at]);
        at += 1 + data[at];
        if (data.size() - at - 1 == data[at] * big_record) {
            big_letters.assign(data.begin() + at + 1, data.end());
        }
    }
    printf("Game text: %zu letters, %zu bytes\n", count, size);
}

static bool shown = false;

// Shift JIS's wide letters as ASCII, one a character; what isn't one is 0x7F.
static std::string read_word(uint8_t* rdram, gpr text) {
    std::string word;
    for (; word.size() < 64; text += 2) {
        int high = MEM_BU(0, text);
        int low = MEM_BU(1, text);
        if (high == 0) {
            break;
        }
        if (high == 0x82 && low >= 0x60 && low <= 0x79) {
            word += (char)('A' + low - 0x60);
        }
        else if (high == 0x82 && low >= 0x81 && low <= 0x9A) {
            word += (char)('a' + low - 0x81);
        }
        else {
            word += high != 0x81 ? '\x7F' : low == 0x40 ? ' ' : low == 0x49 ? '!' : low == 0x48 ? '?' : '\x7F';
        }
    }
    return word;
}

// The word at `text` in the translation, and how many letters of the game's stay before it.
static const Word* find_word(uint8_t* rdram, gpr text, int& kept) {
    std::string word = read_word(rdram, text);
    kept = word.size() > 2 && word[0] == '\x7F' ? 2 : 0;
    auto found = words.find(word.substr(kept));
    return found == words.end() ? nullptr : &found->second;
}

void mp_game_text::set_enabled(bool value) {
    enabled = value;
}

void mp_game_text::init(uint8_t* rdram, recomp_context*) {
    load();
    shown = enabled && table != original_table;
    for (size_t i = 0; shown && i < letters.size(); i += letter_record) {
        MEM_B(letters[i], widths) = letters[i + 1];
    }
    for (size_t i = 0; shown && i < big_codes.size(); i++) {
        MEM_B(i, big_table) = big_codes[i];
    }
    for (int i = 0; shown && i < prompt_count; i++) {
        int kept;
        const Word* word = find_word(rdram, MEM_W(i * 8, prompts), kept);
        if (word != nullptr) {
            MEM_H(i * 8 + 4, prompts) = word->window;
        }
    }
}

extern "C" gpr mp_game_text_table(gpr rom) {
    return shown && (uint32_t)rom == original_table ? (gpr)(int32_t)table : rom;
}

static int loaded_sheet = 0;

// A sheet of big letters: the file's number as the game asks for it, and then where it is.
extern "C" void mp_game_big_letters_file(gpr file) {
    loaded_sheet = (int16_t)file;
}

extern "C" void mp_game_big_letters(uint8_t* rdram, gpr sheet) {
    if (!shown || loaded_sheet != big_sheet) {
        return;
    }
    // The sheet's first word is where its pictures' records are, 12 bytes each, the first word where its texels are.
    gpr records = sheet + MEM_W(0, sheet);
    for (size_t i = 0; i < big_letters.size(); i += big_record) {
        gpr texels = sheet + MEM_W(big_letters[i] * 12, records);
        for (size_t j = 0; j < big_texels; j++) {
            MEM_B(j, texels) = big_letters[i + 1 + j];
        }
    }
}

static const Word* converted = nullptr;
static gpr converted_to = 0;
static int converted_kept = 0;

extern "C" void mp_game_word(uint8_t* rdram, gpr to, gpr text) {
    converted = shown ? find_word(rdram, text, converted_kept) : nullptr;
    converted_to = to;
}

extern "C" void mp_game_word_end(uint8_t* rdram) {
    if (converted == nullptr) {
        return;
    }
    gpr to = converted_to + converted_kept;
    for (uint8_t letter : converted->text) {
        MEM_B(0, to) = letter;
        to++;
    }
    MEM_B(0, to) = 0;
    converted = nullptr;
}

// font: the font's file in the game's memory, whose third word is where its pictures begin.
extern "C" void mp_game_text_font(uint8_t* rdram, gpr font, gpr code) {
    if (!shown) {
        return;
    }
    gpr pictures = font + MEM_W(8, font);
    for (size_t i = 0; i < letters.size(); i += letter_record) {
        if (letters[i] == (uint8_t)code) {
            gpr picture = pictures + (letters[i] - first_letter) * (int)letter_bytes;
            for (size_t j = 0; j < letter_bytes; j++) {
                MEM_B(j, picture) = letters[i + 2 + j];
            }
            return;
        }
    }
}
