---
type: document
title: "MySQL Data Types"
description: "A list of MySQL data types, including numeric, date and time, and string types."
tags:
  - "mysql"
  - "data_types"
resource: "mysql_data_types"
timestamp: "2026-12-16"
---

# Numeric Data Types

TINYINT(size)
Allows signed integers -128 to 127 and 0 to 255 unsigned integers.
storage size- 1 byte

SMALLINT(size)
Allows signed integers from -32768 to 32767 and 0 to 65535 unsigned integers.
Storage size -2 bytes

MEDIUMINT(size)
Allows signed integers from -8388608 to 8388607 and 0 to 16777215 unsigned integers.
Storage size-3 bytes

INT(size)
Allows signed integers from -2147483638 to 214747483637 and 0 to 4294967925 unsigned integers.
Storage size-4 bytes

BIGINT(size)
Allows signed integers from -9223372036854775808 to 9223372036854775807 and 0 to 18446744073709551615 unsigned integers.
Storage size-8 bytes

# FLOAT(size,d)
Allows small numbers with floating decimal point. The size parameter is used to specify the maximum
number of digits, and the d parameter is used to specify the maximum number of digits to the right of the
decimal. Storage size- 4 bytes

# DOUBLE(size,d)
Allows large numbers with floating decimal point. The size parameter is used to specify the maximum
number of digits, and the d parameter is used to specify the maximum number of digits to the right of the
decimal. Storage size- 8 bytes

# DECIMAL(size,d)
Allows storing DOUBLE as a string, so that there is a fixed decimal point. The size parameter is used to
specify the maximum number of digits, and the d parameter is used to specify the maximum number of digits to
the right of the decimal. Storage size- Varies

# String DataTypes

CHAR(size)
Holds up to 255 characters and allows a fixed length string.(Declared column length of characters *
Number of bytes) <= 255

VARCHAR(size)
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

# Date & Time Types

YEAR()
Holds the value of year either in a two digit or in a four-digit format. Year values in the range (70-99) are
converted to (1970-1999), and year values in the range (00-69) are converted to (2000-2069).Storage
required- 1 byte

DATE()
Holds the date values in the format: YYYY-MM-DD, where the supported range is (1000-01-01) to (9999-
12-31). Storage required- 3 bytes

TIME()
Holds the time values in the format: HH:MI:SS, where the supported range is (-838:59:59) to (838:59:59).
Storage required-3 bytes + fractional seconds storage

DATETIME()
A combination of date and time values in the format: YYYY-MM-DD HH:MI:SS, where the supported range is from ‘1000-01-01 00:00:00’ to ‘9999-12-31 23:59:59’. Storage required- 5 bytes + fractional seconds storage

<!-- OKF_AUTO_LINKS_START -->

## Related Knowledge

- [CHAR(size)](string_data_types.md)
- [Numeric Data Types](mysql_numeric_data_types.md)
- [Date & Time Types](mysql_date_time_types.md)

<!-- OKF_AUTO_LINKS_END -->
