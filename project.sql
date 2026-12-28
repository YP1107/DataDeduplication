-- User table
CREATE TABLE userTable (
    userId INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    userName VARCHAR(50) NOT NULL UNIQUE,
    passwords VARCHAR(50) NOT NULL,
    emailId VARCHAR(50) NOT NULL
);

-- User file table
CREATE TABLE userFile (
    userFileId INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    userId INT NOT NULL,
    fileName VARCHAR(500) NOT NULL,
    fileDateTime DATETIME DEFAULT CURRENT_TIMESTAMP,
    versionNo INT DEFAULT 1,
    versionOf INT DEFAULT NULL,
    fileSize BIGINT,
    UNIQUE KEY uniqueFile (userId, fileName),
    FOREIGN KEY (userId) REFERENCES userTable(userId) ON DELETE CASCADE
);

-- Hash table
CREATE TABLE hashTable (
    shaId INT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    userFileId INT NOT NULL,
    rollHash BIGINT NOT NULL,
    sha256 VARCHAR(64) NOT NULL,
    chunkSize INT,
    FOREIGN KEY (userFileId) REFERENCES userFile(userFileId) ON DELETE CASCADE
);

-- File details table (maps file chunks to hashes)
CREATE TABLE fileDetails (
    userFileId INT NOT NULL,
    shaId INT NOT NULL,
    FOREIGN KEY (userFileId) REFERENCES userFile(userFileId) ON DELETE CASCADE,
    FOREIGN KEY (shaId) REFERENCES hashTable(shaId) ON DELETE CASCADE,
    PRIMARY KEY (userFileId, shaId)
);

-- SHA count table
CREATE TABLE shaTable (
    sha256Value VARCHAR(64) PRIMARY KEY,
    shaCount INT DEFAULT 1
);
CREATE TABLE IF NOT EXISTS chunkTable (
    chunkId INT AUTO_INCREMENT PRIMARY KEY,
    fileId INT NOT NULL,
    chunkData LONGBLOB NOT NULL,
    sha256 VARCHAR(64) NOT NULL,
    uploadTime TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (fileId) REFERENCES fileTable(fileId)
);



