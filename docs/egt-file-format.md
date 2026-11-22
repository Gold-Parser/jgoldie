# Enhanced Grammar Tables (.egt) File

 

## Overview

One of the primary goals of the GOLD Parsing System is to support any number of programming languages. To accomplish this, the logic used to construct parse tables is logically removed from the algorithms that do the actual parsing.

When a grammar is analyzed by the GOLD Builder, parse tables are constructed for the Deterministic Finite Automata (DFA) and LALR algorithms. Both the `DFA` and `LALR` algorithms are simple automatas, and can be easily implemented in different programming languages with a minimum of code. The Engine has already been implemented in Visual Basic, C++, C#, ANSI C, Java and Delphi.

Once the parse tables are constructed, they can be saved to an Enhanced Grammar Tables file (.egt). This file is platform and programming language independent. As a result, different implementations of the Engine can load the file and use its information.

This documentation contains information on the EGT file format and contents.

# File Structure Overview

## Introduction

First, it is important to differentiate between the file's format and the file's content. When a document is saved to a file (for instance, a Microsoft Word file) it can be later retrieved and the work continued. This is possible since the application knows how information is stored and can, therefore, read its contents reliably. On the other hand, the actual content of the document can differ greatly from one file to the next (i.e. a report on Sacramento to an essay on parsing techniques).

This section describes the file format used. This documentation also contains a description of the Compiled Grammar Table file's `content`.

## Data Structures

The file format is rather simple:

The first data structure in the file is the File Header which contains a null-terminated `Unicode` string. This string contains the the name and version of the type of information stored in the files records. In the case of a Compiled Grammar Table file, the file will contain the text:

|                        |
|------------------------|
| GOLD Parser Tables/5.0 |

Since this string is stored in `Unicode` format, there are two bytes per each character give a total size of  (22+1)\*2 = 46 bytes. The header should be read as any normal Unicode string, since its size could change depending its contents.

Following the Unicode string that consists the Header, the file will contain one or more `records`.

## Design Considerations

The file format used to save the Enhanced Grammar Tables was based on following principles:

1. The file should be closely related to the previous "Compiled Grammar Table" format.
2. The file will normally be written to only once (when created) then then only read from sequentially
3. The amount of information saved to the file will not be enormous, so data storage overhead is not an issue.
4. The format should be easy to implement on numerous platforms. In other words, to be very simple structurally.
5. The file structure should allow data structures to be added or expanded as needed in the future.
6. The file structure should allow addition types of records to be added, if needed.

# File Structure: Records

 

Each logical record starts with a byte containing the value 77. This is the ASCII code for the letter "M", which, in turn, stands for multitype. So far, this is the only type of record stored in the file; however, it is possible, in the future, to add more types such as pictures, sounds, additional parse information, and other files.

Following the first byte, there is a two byte unsigned integer that contains the total number of entries in the record. The number is stored in `Little Endian` format, which means the least significant byte is stored first. This is the format used on the Intel family of processors and is the standard used by most file formats. Also, please note, this value is not the number of bytes to follow, but instead the number of different data types are stored. You should implement a simple "for-loop" to read the entries from the file.

Each multitype row can contain any assortment of Boolean, Byte, Empty, Integer, and String `entries`. In future implementations of this file format, more entry types can be created.

# File Structure: Entries

## Overview

Each `record structure` consists of a series of entries which, in turn, can hold any number of data types. Preceding each entry is an identification byte which denotes the type of data which is stored. Based on this information, the appropriate number of bytes and the manner in which they are read can be deduced.

## Entries

### Empty

The entry only consists of an identification byte containing the value 69; the ASCII value of 'E'. This type of entry is used to represent a piece of information that has not been defined for reserved for future use. It has no actual value and should be interpreted as a logical NULL.

### Byte

A "byte" entry is preceded by a single byte containing the value 98; the ASCII value for 'b'. The next byte contains the actual information stored in the entry. This is a rather inefficient method for storing a mass number of bytes given that there is as much overhead as actual data. But, in the case of storing small numbers, it does save a byte over using an integer entry.

### Boolean

A Boolean entry is preceded by a byte containing the value 66; the ASCII value for 'B'. This entry is identical in structure to the Byte except the second byte will only contain a 1, for True, or a 0 for False.

### Integer

This is the most common entry used to store the Compiled Grammar Table information. Following the identification byte, the integer is stored using `Little-Endian` byte ordering. In other words, the least significant byte is stored first.

### String

A string entry starts with a byte containing the value 83, which is the ASCII value for "S". This is immediately followed by a sequence of 1 or more Unicode characters which are terminated by a null.

# Record Overview

## Introduction

First, it is important to differentiate between the file's format and the file's content. When a document is saved to a file (for instance, a Microsoft Word file) it can be later retrieved and the work continued. This is possible since the application knows how information is stored and can, therefore, read its contents reliably. On the other hand, the actual content of the document can differ greatly from one file to the next (i.e. a report on Sacramento to an essay on parsing techniques).

This section describes the contents of the Compiled Grammar Table file. This documentation also contains a description of the file's `format`.

## Records

The information for the compiled grammar is stored using eight separate types of "records":

- Property
- Table Counts
- Character Set
- Symbol
- Group
- Production
- Initial States
- DFA State
- LALR State

# Property Record

## Format

Property records occur at the beginning of the file and contain information about the grammar as well as attributes that affect how the grammar functions. The record is preceded by a byte field that contains the value 112, the ASCII code for the letter 'p'. The record contains an index, the property name, and its associated value. The idea is to allow additional information to be added in the future. This may include more information about the grammar and/or user-defined meta-data.

## Fields

### Contents

| Name  | Type    | Description                                                                                                                                                                                                                                                                                    |
|-------|---------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Index | Integer | The index value, described below, is unique for each different property stored in the file. Some properties have a specific index. This index, which is zero, delimited, can be stored directly in an array. Or, it can be ignored and the table can be constructed using the property's name. |
| Name  | String  | The name of the property.                                                                                                                                                                                                                                                                      |
| Value | String  | The value of the property.                                                                                                                                                                                                                                                                     |

### Index Constants

| Index | Property Name     | Description                                                                                                                                                                                 |
|-------|-------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 0     | Name              | The name of the grammar.                                                                                                                                                                    |
| 1     | Version           | This field contains the version of the grammar. The value can be any string; not just a number.                                                                                             |
| 2     | Author            | This is not a necessary field, but credit to the author should be included in any completed work.                                                                                           |
| 3     | About             | This is a general-purpose field the designer can use to specify some notes about the grammar. Like, the name, version and author, this field does not affect the actual parsing algorithms. |
| 4     | Character Set     | This field contains the character set used by the Character Set table. For now, it will always be 'Unicode'. However, other character sets could be supported in the future.                |
| 5     | Character Mapping | Any character mapping that is used is stored in this field.                                                                                                                                 |
| 7     | Generated By      | This field contains the name and version of the application that created the file.                                                                                                          |
| 6     | Generated Date    | Date the file was created in "yyyy-mm-dd hh:mm:ss" format.                                                                                                                                  |

# Table Counts Records

## Format

This is a single record that will stored before any records containing information about symbols, sets, rules or state table information. The first field of the record contains a byte with the value 116 - the ASCII  code for the letter 't'.

## Fields

Each value contains the total number of objects for each of the listed tables. All indexing starts at 0 and ranges from 0 to the count - 1.

| Item                | Type    | Description                                               |
|---------------------|---------|-----------------------------------------------------------|
| Symbol Table        | Integer | The number of symbols in the language.                    |
| Character Set Table | Integer | The number of character sets used by the DFA state table. |
| Rule Table          | Integer | The number of rules/productions in the language.          |
| DFA Table           | Integer | The number of Deterministic Finite Automata states.       |
| LALR Table          | Integer | The number of LALR States.                                |
| GroupTable          | Integer | The number of lexical groups.                             |

# File Content: Character Set Table

## Structure

Each record describing a member in the Character Set Table is preceded by a byte field containing the value 99 - the ASCII value of "c". This table is used by the DFA State Table to store the valid characters for each edge in the DFA state machine. The file will contain one of these records for each character set used in the table. The `Table Count` record, which precedes any character set records, will contain the total number of entries.

## Fields

| Name       | Type    | Description                                                                                                                                                                                                       |
|------------|---------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Index      | Integer | This field contains the index of the character set in the Character Set Table. The character set should be stored into the table at this value.                                                                   |
| Characters | String  | This field contains a string representing containing the character set. The characters are sorted by their Unicode code-points. This means, a binary search can be used to look if a character exists in the set. |

# Symbol Record

## Structure

Each record describing a symbol in the Symbol Table is preceded by a byte containing the value 83 - the ASCII value of "S". The file will contain one of these records for each symbol in the grammar. The `Table Count` record, which precedes any symbol records, will contain the total number of symbols.

## Fields

| Item  | Type    | Description                                                                                                           |
|-------|---------|-----------------------------------------------------------------------------------------------------------------------|
| Index | Integer | This parameter holds the index of the symbol in the Symbol Table. The symbol should be stored directly at this Index. |
| Name  | String  | The name of the symbol is stored as a Unicode string.                                                                 |
| Kind  | Integer | This number denotes the kind (or type) of the symbol.  The description of each constant is described below:           |

## Symbol 'Type' Constants

| Value | Name        | Description                                                                                                                                    |
|-------|-------------|------------------------------------------------------------------------------------------------------------------------------------------------|
| 0     | Nonterminal | Normal Nonterminal                                                                                                                             |
| 1     | Terminal    | Normal Terminal                                                                                                                                |
| 2     | Noise       | Noise terminal. These are ignored by the parser. Comments and whitespace are considered 'noise'.                                               |
| 3     | End of File | End Character - End of File. This symbol is used to represent the end of the file or the end of the source input.                              |
| 4     | Group Start | Lexical group start.                                                                                                                           |
| 5     | Ground End  | Lexical group end. Groups can end with normal terminals as well.                                                                               |
| 6     | Decremented | This was used in the CGT file format. It is not used in EGT.                                                                                   |
| 7     | Error       | Error Terminal. If the parser encounters an error reading a token, this kind of symbol can used to differentiate it from other terminal types. |

# Group Record

## Format

Group records occur after all the `Symbol Records`. The record is preceded by a byte field that contains the value 103, the ASCII code for the letter 'g'.

## Fields

### Initial Fields

| Name            | Type    | Description                                                                         |
|-----------------|---------|-------------------------------------------------------------------------------------|
| Index           | Integer | The table index of the group in the Group Table. The values are zero-indexed.       |
| Name            | String  | The name of the group.                                                              |
| Container Index | Integer | Index in the Symbol Table of the group's container symbol                           |
| Start Index     | Integer | Index in the Symbol Table of the group's start symbol                               |
| End Index       | Integer | Index in the Symbol Table of the group's end symbol                                 |
| Advance Mode    | Integer | Contains a constant indicating how the group will advance. See below.               |
| Ending Mode     | Integer | Contains a constant indicating how the group will handle the end symbol. See below. |
| Reserved        | Empty   | Reserved for future use.                                                            |
| Nesting 1 .. n  |         | Described Below.                                                                    |

### Nesting

The end of the record contains zero or more group indexes. These are allowed to be nested within the current group

| Name  | Type    | Description                                                                   |
|-------|---------|-------------------------------------------------------------------------------|
| Index | Integer | The table index of the group in the Group Table. The values are zero-indexed. |

### Advance Mode

| Index | Property Name | Description                                             |
|-------|---------------|---------------------------------------------------------|
| 0     | Token         | The group will advance a token at a time.               |
| 1     | Character     | The group will advance by just one character at a time. |

### Ending Mode

| Index | Property Name | Description                                        |
|-------|---------------|----------------------------------------------------|
| 0     | Open          | The ending symbol will be left on the input queue. |
| 1     | Closed        | The ending symbol will be consumed.                |

# Production Record

## Format

Each record describing a rule in the Rule Table is preceded by a byte field containing the value 82 - the ASCII code for 'R'. The file will contain one of these records for each rule in the grammar. The `Table Count` record, which precedes any rule records, will contain the total number of rules.

## Fields

| Item                   | Type    | Description                                                                                                                                                                                                                     |
|------------------------|---------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Index                  | Integer | This parameter holds the index of the rule in the Rule Table. The resulting rule should be stored at this Index.                                                                                                                |
| Nonterminal            | Integer | Each rule derives a single nonterminal symbol. This field contains the index of the symbol in the `Symbol Table`                                                                                                                |
| Reserved               | Empty   | This field is reserved for future use.                                                                                                                                                                                          |
| Symbol 0 ... n | Integer | The remaining entries in the record will contain a series of indexes to symbols in the Symbol Table. These constitute the symbols, both terminals and nonterminals, that define the rule. There can be 0 or more total symbols. |

# Initial States Record

## Format

The Initial State record only occurs once in the Compiled Grammar Table file. It will contain the initial states for both the DFA and LALR algorithms.  The record is preceded by a byte field contains the value 73, the ASCII code for the letter 'I'.

## Fields

| Item | Type    | Description                                                                                                                                                            |
|------|---------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| DFA  | Integer | The initial state in the `Deterministic Finite Automata` table. Normally, due to how the generation algorithm is implemented, this value should be 0 |
| LALR | Integer | The initial state in the LALR state table. Like the DFA state table, this value should normally be 0.                                             |

# DFA State Record

## Format

Each record describing a state in the DFA State Table is preceded by a byte field containing the value 68 - the ASCII code for "D". The file will contain one of these records for each state in the table. The `Table Count` record, which precedes any DFA records, will contain the total number of   states.

The record contains information about the state itself: where it is located in the `DFA` State table and what symbols can be accepted (if any). Following this, there is a series of fields which describe each edge of the states. A `DFA` state can contain 0 or more edges, or links, to other states in the Table. These are organized in groups of 3 and will constitute the rest of the record.

## Fields

### Initial Fields

| Item              | Type    | Description                                                                                                                                                                                            |
|-------------------|---------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Index             | Integer | This parameter holds the index of the DFA state in the DFA State Table.                                                                                                                                |
| Accept State?     | Boolean | Each DFA state can accept one of the grammar's terminal symbols. If the state accepts a terminal symbol, the value will be set to True and the Accept Index parameter will contain the symbol's index. |
| Accept Index      | Integer | If the state accepts a terminal symbol, this field will contain the symbol's index in the `Symbol Table`. Otherwise, the value in this field should be ignored.                     |
| Reserved          | Empty   | This field is reserved for future use.                                                                                                                                                                 |
| Edge 1 .. n |         | Described below.                                                                                                                                                                                       |

### Edge 1 .. n

| Value               | Type    | Description                                                                                                                                                                                                                                                             |
|---------------------|---------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Character Set Index | Integer | Each edge contains a series of characters that are used to determine whether the Deterministic Finite Automata will follow it. The actual set of valid characters is not stored in this field, but, rather, an index in the `Character Set Table`. |
| Target Index        | Integer | Each edge is linked to state in the DFA Table. This field contains the index of that state.                                                                                                                                                                             |
| (Reserved)          | Empty   | This field is reserved for future use.                                                                                                                                                                                                                                  |

# LALR State Record

## Format

Each record describing a state in the LALR State Table is preceded by a byte field containing the value 76 - the ASCII code for "L". The file will contain one of these records for each state in the table. The `Table Count` record, which precedes any LALR records, will contain the total number of states.

A `LALR` State contains a series of actions that are performed based on the next token. The record mostly consists of a series of fields (in groups of 4) which describe each of these actions.

## Fields

### Initial Fields

| Item          | Type    | Description                                                          |
|---------------|---------|----------------------------------------------------------------------|
| Index         | Integer | This parameter holds the index of the state in the LALR State Table. |
| Reserved      | Empty   | This field is reserved for future use.                               |
| Action 1 .. n |         | Described below.                                                     |

### Action 1 .. n

| Value        | Type    | Description                                                                                                                                        |
|--------------|---------|----------------------------------------------------------------------------------------------------------------------------------------------------|
| Symbol Index | Integer | This field contains the index in the `Symbol Table`.                                                                            |
| Action       | Integer | This field contains a value that represents the action that LALR parsing engine is to take based on the symbol. These values are enumerated below. |
| Target       | Integer | Depending on the value of the Action field, the target will hold different types of information.                                                   |
| Reserved     | Empty   | This field is reserved for future use.                                                                                                             |

### 'Action' Constants

| Value | Name   | Description                                                                                                                                                                                                                                                             |
|-------|--------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1     | Shift  | This action indicates the symbol is to be shifted. The Target field will contain the index of the state in the LALR State table that the parsing engine will advance to.                                                                                                |
| 2     | Reduce | This action denotes that the parser can reduce a rule. The Target field will contain the index of the rule in the Rule Table.                                                                                                                                           |
| 3     | Goto   | This action is used when a rule is reduced and the parser jumps to the state that represents the shifted nonterminal. The Target field will contain the index of the state in the LALR State table that the parsing engine will jump to after a reduction if completed. |
| 4     | Accept | When the parser encounters the Accept action for a given symbol, the source text is accepted as correct and complete. In this case, the Target field is not needed and should be ignored.                                                                               |