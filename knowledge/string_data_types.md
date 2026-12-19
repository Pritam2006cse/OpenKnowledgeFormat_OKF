---
type: document
title: "String Data Types"
description: "A list of string data types in MySQL, including fixed and variable length strings."
tags:
  - "string"
  - "data_types"
resource: "string_data_types"
timestamp: "2026-12-16"
---

# CHAR(size)

Holds up to 255 characters and allows a fixed length string.(Declared column length of characters *
Number of bytes) <= 255

# VARCHAR(size)

Holds up to 255 characters and allows a variable length string. If you store characters greater than 55,
then the data type will be converted to TEXT type. • String value(Len) + 1 WHERE column values require 0 − 255 bytes
• String value(Len) + 2 bytes WHERE column values may require more than 255 bytes

# TINYTEXT

Allows a string with a maximum length of 255 characters. Actual length in bytes of String value(Len) + 1 bytes, where Len < 28

# TEXT

Allows a string with a maximum length of 65,535 characters Actual length in bytes of String value(Len) + 2 bytes, where Len < 216

# BLOB
Holds up to 65,535 bytes of data, and is used for Binary Large Objects. Actual length in bytes of String value(Len) + 2 bytes, where Len < 216

# MEDIUMTEXT
Allows a string with a maximum length of 16,777,215 characters. Actual length in bytes of String value(Len) + 3 bytes, where Len < 224

# MEDIUMBLOB
Holds up to 16,777,215 bytes of data, and is used for Binary Large Objects. Actual length in bytes of String value(Len) + 3 bytes, where Len < 224

# LONGTEXT
Allows a string with a maximum length of 4,294,967,295 characters. Actual length in bytes of String value(Len) + 4 bytes, where Len < 232

# LONGBLOB
Holds up to 4,294,967,295 bytes of data, and is used for Binary Large Objects. Actual length in bytes of String value(Len) + 4 bytes, where Len < 232

# ENUM(x,y,z,etc.)
Allows you to enter a list of possible values, with the maximum to be 65535 values. Just in case a value is
inserted which is not present in the list, a blank value will be inserted. 1 or 2 bytes, depending on the
number of enumeration values (65,535 values maximum)

# SET
This data type is similar to ENUM, but SET can have up to 64 list items and can store more than one choice. 1, 2, 3, 4, or 8 bytes, depending on the number of set members (64 members maximum)

<!-- OKF_AUTO_LINKS_START -->

## Related Knowledge

- [Numeric Data Types](mysql_data_types.md)
- [Numeric Data Types](mysql_numeric_data_types.md)
- [Date & Time Types](mysql_date_time_types.md)

<!-- OKF_AUTO_LINKS_END -->
