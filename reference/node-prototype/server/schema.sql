PRAGMA foreign_keys=ON;
PRAGMA journal_mode=WAL;
CREATE TABLE IF NOT EXISTS user_account(
 id INTEGER PRIMARY KEY, account TEXT UNIQUE COLLATE NOCASE, email TEXT UNIQUE COLLATE NOCASE,
 name TEXT NOT NULL, className TEXT, hash TEXT NOT NULL, frozen INTEGER DEFAULT 0);
CREATE TABLE IF NOT EXISTS user_role(
 uid INTEGER REFERENCES user_account, role TEXT CHECK(role IN ('student','teacher','admin')),PRIMARY KEY(uid,role));
CREATE TABLE IF NOT EXISTS session(
 digest TEXT PRIMARY KEY,uid INTEGER REFERENCES user_account,role TEXT,expires INTEGER);
CREATE TABLE IF NOT EXISTS course_category(
 id INTEGER PRIMARY KEY, name TEXT UNIQUE, parent INTEGER REFERENCES course_category);
CREATE TABLE IF NOT EXISTS course(
 id INTEGER PRIMARY KEY,teacher INTEGER REFERENCES user_account,category INTEGER REFERENCES course_category,
 title TEXT, intro TEXT, cover INTEGER, rights TEXT, version INTEGER DEFAULT 1,
 state TEXT CHECK(state IN ('草稿','待审核','已发布','已驳回','已下架')));
CREATE TABLE IF NOT EXISTS course_chapter(
 id INTEGER PRIMARY KEY AUTOINCREMENT,cid INTEGER REFERENCES course, title TEXT);
CREATE TABLE IF NOT EXISTS course_resource(
 id INTEGER PRIMARY KEY AUTOINCREMENT,chapter INTEGER REFERENCES course_chapter ON DELETE CASCADE,
 title TEXT, url TEXT, seconds REAL, attachment TEXT);
CREATE TABLE IF NOT EXISTS review_record(
 id INTEGER PRIMARY KEY, cid INTEGER REFERENCES course, submitted TEXT, reviewer INTEGER REFERENCES user_account,
 decision TEXT, comment TEXT, reviewed TEXT);
CREATE TABLE IF NOT EXISTS enrollment(
 uid INTEGER REFERENCES user_account,cid INTEGER REFERENCES course,joined TEXT,PRIMARY KEY(uid,cid));
CREATE TABLE IF NOT EXISTS learning_note(
 id INTEGER PRIMARY KEY AUTOINCREMENT,uid INTEGER REFERENCES user_account,vid INTEGER REFERENCES course_resource,
 pos REAL, body TEXT,created TEXT,version INTEGER DEFAULT 1);
CREATE INDEX IF NOT EXISTS own_notes ON learning_note(uid,vid,created);
CREATE TABLE IF NOT EXISTS learning_progress(
 id INTEGER PRIMARY KEY,uid INTEGER REFERENCES user_account,vid INTEGER REFERENCES course_resource,
 pos REAL,start REAL,stop REAL,spent REAL,created TEXT);
CREATE INDEX IF NOT EXISTS watch_history ON learning_progress(uid,vid,created);
CREATE TABLE IF NOT EXISTS exercise(
 id INTEGER PRIMARY KEY AUTOINCREMENT,chapter INTEGER REFERENCES course_chapter ON DELETE CASCADE,
 opens TEXT, closes TEXT);
CREATE TABLE IF NOT EXISTS question(
 id INTEGER PRIMARY KEY AUTOINCREMENT,eid INTEGER REFERENCES exercise ON DELETE CASCADE,
 kind TEXT,stem TEXT,options TEXT,correct INTEGER,points REAL,explanation TEXT);
CREATE TABLE IF NOT EXISTS answer_record(
 id INTEGER PRIMARY KEY,uid INTEGER REFERENCES user_account,eid INTEGER REFERENCES exercise,
 answers TEXT,score REAL,total REAL,created TEXT);
CREATE TABLE IF NOT EXISTS operation_log(
 id INTEGER PRIMARY KEY,uid INTEGER REFERENCES user_account,action TEXT,target TEXT,detail TEXT,created TEXT);
CREATE TABLE IF NOT EXISTS receipt(
 uid INTEGER REFERENCES user_account,key TEXT,signature TEXT,response TEXT,PRIMARY KEY(uid,key));
PRAGMA user_version=1;
