CREATE TABLE IF NOT EXISTS workspace_review_files (
    review_id INTEGER NOT NULL REFERENCES workspace_reviews(review_id),
    file_id INTEGER NOT NULL REFERENCES workspace_files(file_id),
    PRIMARY KEY(review_id,file_id)
);
