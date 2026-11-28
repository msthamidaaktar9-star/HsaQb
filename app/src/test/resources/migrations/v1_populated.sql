-- Representative populated Room-v1 database fixture. Schema is created from the canonical v1.1 SQL.
-- Timestamps are synthetic Unix epoch milliseconds; media files themselves are outside this SQL fixture.
INSERT INTO board_catalog(board_id, code, display_name, board_kind, is_archived, sort_order, created_at, updated_at)
VALUES('brd_custom_fixture', 'MY_BOARD', 'আমার বোর্ড', 'CUSTOM', 1, 100, 1700000000100, 1700000000100);

INSERT INTO type_cq_subjects(subject_id, name, sort_order, created_at, updated_at)
VALUES('t_subject_1', 'পদার্থবিজ্ঞান', 1, 1700000000200, 1700000000200);
INSERT INTO type_cq_chapters(chapter_id, subject_id, name, sort_order, created_at, updated_at)
VALUES('t_chapter_1', 't_subject_1', 'আলো', 1, 1700000000201, 1700000000201);
INSERT INTO type_cq_topics(topic_id, chapter_id, name, sort_order, created_at, updated_at)
VALUES('t_topic_1', 't_chapter_1', 'প্রতিফলন', 1, 1700000000202, 1700000000202);
INSERT INTO type_cq_stimuli(stimulus_id, topic_id, stimulus_text, rating, reference_text, created_at, updated_at)
VALUES('t_stimulus_1', 't_topic_1', 'একটি আয়নার সামনে বস্তু রাখা হলো।', 4, 'উদাহরণ রেফারেন্স', 1700000000203, 1700000000203);
INSERT INTO type_cq_questions(question_id, fts_id, stimulus_id, topic_id, question_type_id, subquestion_label, marks, question_text, short_answer, rating, sort_order, created_at, updated_at)
VALUES('t_question_1', 101, 't_stimulus_1', 't_topic_1', 'qt_knowledge', 'ক', 1, 'প্রতিফলন কী?', 'আলোর ফিরে আসা।', 4, 1, 1700000000204, 1700000000204);
INSERT INTO type_cq_stimulus_boards(id, stimulus_id, board_code, year, sort_order)
VALUES('t_stimulus_board_1', 't_stimulus_1', 'DHA', 2024, 0);
INSERT INTO type_cq_question_boards(id, question_id, board_code, year, sort_order)
VALUES('t_question_board_1', 't_question_1', 'MY_BOARD', 2023, 0);
INSERT INTO type_cq_question_categories(category_id, name, description, color, icon, sort_order, is_archived, created_at, updated_at)
VALUES('t_category_1', 'গুরুত্বপূর্ণ', '', '', '', 1, 0, 1700000000205, 1700000000205);
INSERT INTO type_cq_question_category_links(question_id, category_id, assigned_at)
VALUES('t_question_1', 't_category_1', 1700000000206);
INSERT INTO type_cq_images(image_id, relative_path, original_name, stored_name, mime_type, width, height, byte_size, sha256, processing_status, created_at, updated_at)
VALUES('t_image_1', 'type_cq/fixture.jpg', 'fixture.jpg', 'fixture.jpg', 'image/jpeg', 640, 480, 12345, 'aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa', 'READY', 1700000000207, 1700000000207);
INSERT INTO type_cq_stimulus_images(stimulus_id, image_id, position, placement)
VALUES('t_stimulus_1', 't_image_1', 0, 'TOP');
INSERT INTO type_cq_solution_parts(part_id, question_id, position, part_type, text_content, image_id, created_at)
VALUES('t_solution_1', 't_question_1', 0, 'IMAGE', NULL, 't_image_1', 1700000000208);

INSERT INTO chapter_cq_subjects(subject_id, name, sort_order, created_at, updated_at)
VALUES('c_subject_1', 'রসায়ন', 1, 1700000000300, 1700000000300);
INSERT INTO chapter_cq_chapters(chapter_id, subject_id, name, sort_order, created_at, updated_at)
VALUES('c_chapter_1', 'c_subject_1', 'পরমাণু', 1, 1700000000301, 1700000000301);
INSERT INTO chapter_cq_stimuli(stimulus_id, chapter_id, stimulus_text, rating, reference_text, created_at, updated_at)
VALUES('c_stimulus_1', 'c_chapter_1', 'পরমাণুর গঠন বিবেচনা করো।', 3, 'অধ্যায় রেফারেন্স', 1700000000302, 1700000000302);
INSERT INTO chapter_cq_questions(question_id, fts_id, stimulus_id, chapter_id, subquestion_label, marks, question_text, short_answer, rating, sort_order, created_at, updated_at)
VALUES('c_question_1', 201, 'c_stimulus_1', 'c_chapter_1', 'খ', 2, 'ইলেকট্রন কী?', 'ঋণাত্মক আধানযুক্ত কণা।', 3, 1, 1700000000303, 1700000000303);
INSERT INTO chapter_cq_stimulus_boards(id, stimulus_id, board_code, year, sort_order)
VALUES('c_stimulus_board_1', 'c_stimulus_1', 'RAJ', 2022, 0);
INSERT INTO chapter_cq_question_boards(id, question_id, board_code, year, sort_order)
VALUES('c_question_board_1', 'c_question_1', 'DHA', 2021, 0);
INSERT INTO chapter_cq_question_categories(category_id, name, description, color, icon, sort_order, is_archived, created_at, updated_at)
VALUES('c_category_1', 'অনুশীলন', '', '', '', 1, 0, 1700000000304, 1700000000304);
INSERT INTO chapter_cq_question_category_links(question_id, category_id, assigned_at)
VALUES('c_question_1', 'c_category_1', 1700000000305);
INSERT INTO chapter_cq_images(image_id, relative_path, original_name, stored_name, mime_type, width, height, byte_size, sha256, processing_status, created_at, updated_at)
VALUES('c_image_1', 'chapter_cq/fixture.jpg', 'fixture.jpg', 'fixture.jpg', 'image/jpeg', 800, 600, 23456, 'bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb', 'READY', 1700000000306, 1700000000306);
INSERT INTO chapter_cq_stimulus_images(stimulus_id, image_id, position, placement)
VALUES('c_stimulus_1', 'c_image_1', 0, 'BOTTOM');
INSERT INTO chapter_cq_solution_parts(part_id, question_id, position, part_type, text_content, image_id, created_at)
VALUES('c_solution_1', 'c_question_1', 0, 'TEXT', 'ইলেকট্রনের আধান ঋণাত্মক।', NULL, 1700000000307);

INSERT INTO papers(paper_id, paper_category_id, short_name, title, subject_line, duration_text, total_marks, note_text, sort_order, created_at, updated_at)
VALUES('paper_1', 'system_uncategorized', 'PHY-1', 'পদার্থবিজ্ঞান মডেল টেস্ট', 'পদার্থবিজ্ঞান', '২ ঘণ্টা', 50, 'সংরক্ষিত পেপার', 1, 1700000000400, 1700000000400);
INSERT INTO paper_sections(section_id, paper_id, title, sort_order)
VALUES('paper_section_1', 'paper_1', 'সৃজনশীল', 1);
INSERT INTO paper_question_items(item_id, paper_id, section_id, type_cq_question_id, chapter_cq_question_id, snapshot_json, sort_order, marks_override, created_at)
VALUES('paper_item_type_1', 'paper_1', 'paper_section_1', 't_question_1', NULL, '{"schemaVersion":1,"scope":"TYPE_CQ"}', 1, 1, 1700000000401);
INSERT INTO paper_question_items(item_id, paper_id, section_id, type_cq_question_id, chapter_cq_question_id, snapshot_json, sort_order, marks_override, created_at)
VALUES('paper_item_chapter_1', 'paper_1', 'paper_section_1', NULL, 'c_question_1', '{"schemaVersion":1,"scope":"CHAPTER_CQ"}', 2, 2, 1700000000402);
INSERT INTO paper_item_overrides(item_id, question_text_override, stimulus_text_override, short_answer_override, solution_json_override, marks_override, updated_at)
VALUES('paper_item_type_1', 'প্রতিফলন ব্যাখ্যা করো।', NULL, NULL, NULL, 2, 1700000000403);
INSERT INTO paper_images(paper_image_id, relative_path, mime_type, width, height, byte_size, sha256, created_at)
VALUES('paper_image_1', 'paper_media/fixture.jpg', 'image/jpeg', 320, 240, 3456, 'cccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccccc', 1700000000404);
INSERT INTO paper_item_images(item_id, paper_image_id, position, placement)
VALUES('paper_item_type_1', 'paper_image_1', 0, 'STIMULUS_TOP');

INSERT INTO operation_journal(operation_id, operation_type, scope, payload_json, status, created_at, updated_at)
VALUES('op_fixture_1', 'IMAGE_IMPORT', 'TYPE_CQ', '{"imageId":"t_image_1"}', 'COMMITTED', 1700000000500, 1700000000501);
