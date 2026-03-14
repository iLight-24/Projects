/**
 * Mushaf Database Generator
 * 
 * Reads 604 page JSON files from quran-recitation-recognizer/mushaf-data/
 * and generates a pre-populated SQLite database compatible with Room.
 * 
 * Output: mushaf_data.db → placed into app/src/main/assets/database/
 * 
 * Tables created match Room entities:
 *   - mushaf_pages (pageNumber PK, surahNumber, startAyah, endAyah, juzNumber, hizbNumber)
 *   - mushaf_lines (id PK auto, pageNumber, lineIndex, type, text, verseRange, surahNumber)
 *   - mushaf_words (id PK auto, lineId, location, word, wordIndex, surahNumber, ayahNumber, isEndOfAyah)
 */

const Database = require('better-sqlite3');
const fs = require('fs');
const path = require('path');

// ── Standard Quran Juz page boundaries (Hafs, Uthmani mushaf) ──
// Juz N starts at page JUZ_START_PAGES[N-1]
const JUZ_START_PAGES = [
    1, 22, 42, 62, 82, 102, 121, 142, 162, 182,
    201, 222, 242, 262, 282, 302, 322, 342, 362, 382,
    402, 422, 442, 462, 482, 502, 522, 542, 562, 582
];

function getJuzForPage(pageNumber) {
    for (let i = JUZ_START_PAGES.length - 1; i >= 0; i--) {
        if (pageNumber >= JUZ_START_PAGES[i]) return i + 1;
    }
    return 1;
}

function getHizbForPage(pageNumber) {
    // Each juz has 2 hizb, each hizb is ~10 pages
    // Hizb boundaries: each hizb is half a juz
    const juz = getJuzForPage(pageNumber);
    const juzStart = JUZ_START_PAGES[juz - 1];
    const juzEnd = juz < 30 ? JUZ_START_PAGES[juz] - 1 : 604;
    const juzPages = juzEnd - juzStart + 1;
    const offsetInJuz = pageNumber - juzStart;
    const hizbInJuz = offsetInJuz < Math.ceil(juzPages / 2) ? 0 : 1;
    return (juz - 1) * 2 + hizbInJuz + 1;
}

// ── Paths ──
const MUSHAF_DATA_DIR = path.resolve(
    'C:/Users/noursi/OneDrive - Check Point Software Technologies Ltd/Desktop/Nour/Quran-recite/quran-recitation-recognizer/mushaf-data'
);
const OUTPUT_DIR = path.resolve(__dirname, '../../app/src/main/assets/database');
const OUTPUT_DB = path.join(OUTPUT_DIR, 'mushaf_data.db');

function main() {
    console.log('Mushaf DB Generator');
    console.log('===================');
    console.log(`Source: ${MUSHAF_DATA_DIR}`);
    console.log(`Output: ${OUTPUT_DB}`);

    // Verify source exists
    if (!fs.existsSync(MUSHAF_DATA_DIR)) {
        console.error(`ERROR: mushaf-data directory not found at ${MUSHAF_DATA_DIR}`);
        process.exit(1);
    }

    // Count available pages
    const pageFiles = fs.readdirSync(MUSHAF_DATA_DIR)
        .filter(f => f.match(/^page-\d{3}\.json$/))
        .sort();
    console.log(`Found ${pageFiles.length} page files`);

    if (pageFiles.length !== 604) {
        console.warn(`WARNING: Expected 604 pages, found ${pageFiles.length}`);
    }

    // Ensure output directory
    fs.mkdirSync(OUTPUT_DIR, { recursive: true });

    // Remove old DB if exists
    if (fs.existsSync(OUTPUT_DB)) {
        fs.unlinkSync(OUTPUT_DB);
    }

    // Create database
    const db = new Database(OUTPUT_DB);
    db.pragma('journal_mode = WAL');
    db.pragma('foreign_keys = ON');

    createTables(db);
    populateData(db, pageFiles);
    createRoomMetadata(db);

    // Verify
    const pageCount = db.prepare('SELECT COUNT(*) as c FROM mushaf_pages').get().c;
    const lineCount = db.prepare('SELECT COUNT(*) as c FROM mushaf_lines').get().c;
    const wordCount = db.prepare('SELECT COUNT(*) as c FROM mushaf_words').get().c;
    console.log(`\nVerification:`);
    console.log(`  Pages: ${pageCount}`);
    console.log(`  Lines: ${lineCount}`);
    console.log(`  Words: ${wordCount}`);

    db.close();
    
    const fileSize = fs.statSync(OUTPUT_DB).size;
    console.log(`\nDatabase size: ${(fileSize / 1024 / 1024).toFixed(2)} MB`);
    console.log('Done!');
}

function createTables(db) {
    db.exec(`
        CREATE TABLE IF NOT EXISTS mushaf_pages (
            pageNumber INTEGER NOT NULL PRIMARY KEY,
            surahNumber INTEGER NOT NULL,
            startAyah INTEGER NOT NULL,
            endAyah INTEGER NOT NULL,
            juzNumber INTEGER NOT NULL,
            hizbNumber INTEGER NOT NULL
        );
        CREATE INDEX IF NOT EXISTS index_mushaf_pages_surahNumber ON mushaf_pages(surahNumber);

        CREATE TABLE IF NOT EXISTS mushaf_lines (
            id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
            pageNumber INTEGER NOT NULL,
            lineIndex INTEGER NOT NULL,
            type TEXT NOT NULL,
            text TEXT NOT NULL,
            verseRange TEXT,
            surahNumber INTEGER,
            qcfText TEXT,
            FOREIGN KEY (pageNumber) REFERENCES mushaf_pages(pageNumber) ON DELETE CASCADE
        );
        CREATE INDEX IF NOT EXISTS index_mushaf_lines_pageNumber ON mushaf_lines(pageNumber);

        CREATE TABLE IF NOT EXISTS mushaf_words (
            id INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
            lineId INTEGER NOT NULL,
            location TEXT NOT NULL,
            word TEXT NOT NULL,
            wordIndex INTEGER NOT NULL,
            surahNumber INTEGER NOT NULL,
            ayahNumber INTEGER NOT NULL,
            isEndOfAyah INTEGER NOT NULL DEFAULT 0,
            qcfText TEXT NOT NULL DEFAULT '',
            FOREIGN KEY (lineId) REFERENCES mushaf_lines(id) ON DELETE CASCADE
        );
        CREATE INDEX IF NOT EXISTS index_mushaf_words_lineId ON mushaf_words(lineId);
        CREATE INDEX IF NOT EXISTS index_mushaf_words_surahNumber_ayahNumber ON mushaf_words(surahNumber, ayahNumber);
    `);
}

function createRoomMetadata(db) {
    // Room's createFromAsset validates schema by checking table structures.
    // We create the room_master_table with an empty identity hash.
    // Room will validate the schema at runtime — with fallbackToDestructiveMigration()
    // it will handle any hash mismatches by re-copying the asset.
    db.exec(`
        CREATE TABLE IF NOT EXISTS room_master_table (
            id INTEGER PRIMARY KEY, 
            identity_hash TEXT
        );
    `);
}

function populateData(db, pageFiles) {
    const insertPage = db.prepare(`
        INSERT INTO mushaf_pages (pageNumber, surahNumber, startAyah, endAyah, juzNumber, hizbNumber)
        VALUES (?, ?, ?, ?, ?, ?)
    `);

    const insertLine = db.prepare(`
        INSERT INTO mushaf_lines (pageNumber, lineIndex, type, text, verseRange, surahNumber, qcfText)
        VALUES (?, ?, ?, ?, ?, ?, ?)
    `);

    const insertWord = db.prepare(`
        INSERT INTO mushaf_words (lineId, location, word, wordIndex, surahNumber, ayahNumber, isEndOfAyah, qcfText)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
    `);

    const insertAll = db.transaction((pageFiles) => {
        let totalWords = 0;

        for (const file of pageFiles) {
            const filePath = path.join(MUSHAF_DATA_DIR, file);
            const data = JSON.parse(fs.readFileSync(filePath, 'utf8'));
            const pageNum = data.page;

            // Collect all words on this page to determine surah/ayah range
            let allWordsOnPage = [];
            for (const line of data.lines) {
                if (line.words) {
                    for (const w of line.words) {
                        const [surah, ayah] = w.location.split(':').map(Number);
                        allWordsOnPage.push({ surah, ayah });
                    }
                }
            }

            // Determine primary surah, start/end ayah
            let surahNumber = 1, startAyah = 1, endAyah = 1;
            if (allWordsOnPage.length > 0) {
                // Primary surah = most common surah on the page
                const surahCounts = {};
                for (const w of allWordsOnPage) {
                    surahCounts[w.surah] = (surahCounts[w.surah] || 0) + 1;
                }
                surahNumber = Number(Object.entries(surahCounts)
                    .sort((a, b) => b[1] - a[1])[0][0]);
                
                // Start ayah = first ayah of primary surah on page
                const primarySurahAyahs = allWordsOnPage
                    .filter(w => w.surah === surahNumber)
                    .map(w => w.ayah);
                startAyah = Math.min(...primarySurahAyahs);
                endAyah = Math.max(...primarySurahAyahs);
            } else {
                // Page with only headers (unlikely but handle it)
                for (const line of data.lines) {
                    if (line.type === 'surah-header' && line.surah) {
                        surahNumber = Number(line.surah);
                    }
                }
            }

            const juz = getJuzForPage(pageNum);
            const hizb = getHizbForPage(pageNum);

            insertPage.run(pageNum, surahNumber, startAyah, endAyah, juz, hizb);

            // Insert lines
            for (let li = 0; li < data.lines.length; li++) {
                const line = data.lines[li];
                const lineType = line.type;
                // Basmala lines may lack a text field
                const lineText = line.text || (lineType === 'basmala' ? 'بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ' : '');
                const verseRange = line.verseRange || null;
                const lineSurah = line.surah ? Number(line.surah) : null;

                const result = insertLine.run(
                    pageNum, line.line, lineType, lineText, verseRange, lineSurah,
                    line.qpcV2 || null
                );
                const lineId = result.lastInsertRowid;

                // Insert words (only for text lines)
                if (line.words && line.words.length > 0) {
                    for (let wi = 0; wi < line.words.length; wi++) {
                        const w = line.words[wi];
                        const parts = w.location.split(':');
                        const wSurah = Number(parts[0]);
                        const wAyah = Number(parts[1]);
                        
                        // Detect end of ayah:
                        // A word is end-of-ayah if the next word (even on the next line) 
                        // has a different ayah number, or the word text contains a verse number marker.
                        let isEndOfAyah = false;
                        if (wi < line.words.length - 1) {
                            // Next word is on the same line
                            const nextParts = line.words[wi + 1].location.split(':');
                            const nextAyah = Number(nextParts[1]);
                            isEndOfAyah = nextAyah !== wAyah;
                        } else {
                            // Last word on this line — check the first word of the next text line
                            let foundNext = false;
                            for (let nli = li + 1; nli < data.lines.length; nli++) {
                                const nextLine = data.lines[nli];
                                if (nextLine.words && nextLine.words.length > 0) {
                                    const nextParts = nextLine.words[0].location.split(':');
                                    const nextAyah = Number(nextParts[1]);
                                    const nextSurah = Number(nextParts[0]);
                                    isEndOfAyah = (nextAyah !== wAyah || nextSurah !== wSurah);
                                    foundNext = true;
                                    break;
                                }
                            }
                            if (!foundNext) {
                                // Last word on the entire page — check for verse number marker
                                isEndOfAyah = /[\u0660-\u0669]+\s*$/.test(w.word) || 
                                              /\d+\s*$/.test(w.word);
                            }
                        }

                        // Clean the word text: remove verse number markers from the word
                        // The verse numbers are appended to the last word of each ayah (e.g. "الرَّحِيمِ ١")
                        let cleanWord = w.word.replace(/\s*[\u0660-\u0669]+\s*$/, '').trim();
                        if (!cleanWord) cleanWord = w.word.trim(); // fallback

                        insertWord.run(lineId, w.location, cleanWord, wi, wSurah, wAyah, isEndOfAyah ? 1 : 0, w.qpcV2 || '');
                        totalWords++;
                    }
                }
            }

            if (pageNum % 100 === 0) {
                console.log(`  Processed ${pageNum}/604 pages...`);
            }
        }

        console.log(`  Total words inserted: ${totalWords}`);
    });

    insertAll(pageFiles);
}

main();
