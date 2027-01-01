CREATE TABLE account (
 id INT PRIMARY KEY AUTO_INCREMENT, login VARCHAR(32) UNIQUE NOT NULL, label VARCHAR(40) NOT NULL,
 passhash CHAR(60) NOT NULL, kind ENUM('admin','agent','customer') NOT NULL,
 enabled INT NOT NULL DEFAULT 1, revision INT NOT NULL DEFAULT 1, created DATETIME NOT NULL
);
CREATE TABLE project (
 id INT PRIMARY KEY AUTO_INCREMENT, name VARCHAR(60) UNIQUE NOT NULL, handler INT NOT NULL,
 days_limit INT NOT NULL, quota INT NOT NULL, hours_limit INT NOT NULL, enabled INT NOT NULL,
 FOREIGN KEY(handler) REFERENCES account(id)
);
CREATE TABLE ticket (
 id INT PRIMARY KEY AUTO_INCREMENT, owner_id INT NOT NULL, handler INT NOT NULL,
 project_id INT NOT NULL, category VARCHAR(60) NOT NULL, title VARCHAR(90) NOT NULL,
 state VARCHAR(10) NOT NULL, days_limit INT NOT NULL, quota INT NOT NULL, used_count INT NOT NULL DEFAULT 0,
 hours_limit INT NOT NULL, deadline DATETIME, due DATETIME, reminded INT NOT NULL DEFAULT 0,
 score INT, created DATETIME NOT NULL, updated DATETIME NOT NULL,
 topic ENUM('投诉','建议') NOT NULL, improvement VARCHAR(16), published DATETIME,
 INDEX(topic,updated),
 FOREIGN KEY(owner_id) REFERENCES account(id), FOREIGN KEY(handler) REFERENCES account(id),
 FOREIGN KEY(project_id) REFERENCES project(id), INDEX(owner_id,updated), INDEX(handler,state,updated),
 INDEX(state,deadline), INDEX(due,reminded), INDEX(published)
);
CREATE TABLE entry (
 id INT PRIMARY KEY AUTO_INCREMENT, ticket_id INT NOT NULL, actor VARCHAR(40) NOT NULL,
 action VARCHAR(16) NOT NULL, body TEXT NOT NULL, picture MEDIUMBLOB, created DATETIME NOT NULL,
 FOREIGN KEY(ticket_id) REFERENCES ticket(id), INDEX(ticket_id,id)
);
CREATE TABLE notice (
 id INT PRIMARY KEY AUTO_INCREMENT, recipient INT NOT NULL, ticket_id INT NOT NULL, event_name VARCHAR(32) NOT NULL,
 created DATETIME NOT NULL, seen INT NOT NULL DEFAULT 0,
 FOREIGN KEY(recipient) REFERENCES account(id), FOREIGN KEY(ticket_id) REFERENCES ticket(id), INDEX(recipient,seen,id)
);
CREATE TABLE audit (
 id INT PRIMARY KEY AUTO_INCREMENT, actor VARCHAR(40) NOT NULL, action VARCHAR(24) NOT NULL,
 target VARCHAR(80) NOT NULL, result VARCHAR(16) NOT NULL, created DATETIME NOT NULL
);
