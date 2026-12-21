-- Databases created before this version still show the old demo names.
UPDATE users SET full_name = 'Adarsh Ray' WHERE username = 'admin' AND full_name = 'Asha Verma';
UPDATE users SET full_name = 'Rohit Sharma' WHERE username = 'analyst' AND full_name = 'Rohan Mehta';
