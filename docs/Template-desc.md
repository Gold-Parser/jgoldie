# Program Templates

## Overview

One of the key obstacles for those using a specific implementation of the Engine is interacting with a table of rules and symbols. Each rule and symbol is to be uniquely identified by a table index. If a rule, for instance, has an index of 10 in the parse tables, the developer must use this value in their programs.

Manually typing each constant definition can be both tedious and problematic - given that a single incorrect constant could be difficult to debug. For most programming languages and scripting languages, the number of rules can easily exceed a hundred.

Program Templates are designed to resolve this issue. Essentially, program templates are a type of tool designed to help the programmer create a "skeleton program" which contains the source code that is necessary to use a particular implementation of the Engine. For instance, if an Engine is created for the Java Programming Language, a Program Template can be used to create a basic skeleton program to use it. This skeleton program would contain the necessary declarations and function calls to the Engine. In other words, Program Templates help a programmer use an Engine.

When a developer creates a new implementation of the Engine, they can create a template containing the bare-minimum code needed to interact with it. Of course, programmers who use a particular implementation of the Engine can create their own templates for whatever reason they need.

Some implementations of the Engine can work with multiple programming languages. These include, for instance, a version created and compiled to a Microsoft ActiveX (COM) object. This can be "plugged" into various development suites such as Microsoft Visual Basic 6, Microsoft C++ 6 and Borland Delphi 7.

Program templates are implemented as simple text files that contain a number of preprocessor-type tags. These tags are used to designate template attributes and to mark where lists will be inserted containing the grammar's symbols and rules. The format of the tags designed to be versatile so that the they can be used to create lists of constants, case statements, or whatever the developer needs.

# Header Tags

## Overview

There are a number of preprocessor fields in each template which contain information about the target programming language, Engine name, author and instructions on how to create identifier names. The order of each field is unimportant, but all should be located at the start of the template file. When the GOLD Parser Builder reads through the program templates in the templates subfolder, it only checks the first 50 or so lines

Most of the fields are informative and have to effect on how the skeleton program is created. However, the fields that related to the format of the identifiers are important.

## Structure

```
[	##TEMPLATE-NAME	Template-Name	]
[	##LANGUAGE	ProgName	]
[	##ENGINE-NAME	Engine-Name	]
[	##AUTHOR	Author-Name	]
[	##FILE-EXTENSION	Extension	]
[	##NOTES		
...		
##END-NOTES		]
```

## Field Descriptions

| Name               | Description                                                                                                                                                                                                                                                       |
|--------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| ##TEMPLATE-NAME    | This field sets the formal name for the template. The name of the programming language and engine can be part of the template name as well as features of the template itself, but this is entirely up to the developer.                                          |
| ##LANGUAGE         | This field contains the name of the template's programming language. The field is merely informative.                                                                                                                                                             |
| ##ENGINE-NAME      | This field designates the name of the GOLD Parser Engine that the template is designed to use. Currently the field is merely informative, but in the future it may be used categorize templates.                                                                  |
| ##AUTHOR           | This field designates the name of the template's author. It is merely informative.                                                                                                                                                                                |
| ##FILE-EXTENSION   | When a skeleton program is created, the file will saved with this extension.                                                                                                                                                                                      |
| ##NOTES            | The notes tag allows the developer to describe the template in detail and add any information that can help the user. Normally, the NOTES tag is used in block form - since the description can be quite lengthy.                                                 |
| ##ID-CASE          | When the GOLD Parser Builder creates identifiers for each constant, the system can put each in either ProperCase or Uppercase. This value should be set to the standard conventions used in the target language. Lowercase will be supported in the next version. |
| ##ID-SEPARATOR     | For readability, many programming languages allow the use of characters, such as underscores and dashes, to be used in identifiers. The value of this field will used in the constant names.                                                                      |
| ##ID-SYMBOL-PREFIX | The value of this field will be added to the front each generated symbol constant.                                                                                                                                                                                |
| ##ID-RULE-PREFIX   | The value of this field will be added to the front each generated rule constant.                                                                                                                                                                                  |
| ##DELIMITER        | This parameter sets the value of the Delimiter variable. This variable is used in the construction of rule and symbol lists.                                                                                                                                      |

## Example

```
##TEMPLATE-NAME 'Visual Basic - ActiveX DLL'
##LANGUAGE 'Visual Basic'
##ENGINE-NAME 'ActiveX DLL'
##AUTHOR 'Devin Cook'
##FILE-EXTENSION 'bas'
##NOTES
This template creates a Visual Basic program for use with the ActiveX DLL
The code will work with both Visual Basic 5 and 6.
##END-NOTES
##ID-CASE Propercase
##ID-SEPARATOR '_'
##ID-SYMBOL-PREFIX 'Symbol'
##ID-RULE-PREFIX 'Rule'
```

# Parameters

## Overview

The Parameters Block can be used to embed different fields about the grammar into the skeleton program. All the "Parameters" that are stored in the Compiled Grammar Table file, are assessable. The block also contains a number of variables about the generated file. Unlike the other blocks, this block is not a loop.

This block was added in Version 2.5 of the Builder.

## Structure

```
##PARAMETERS
...
##END-PARAMETERS
```

## Variables

### Grammar Parameters

| Name            | Description                                                                                                                                                         |
|-----------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| %About%         | This variable contains the content of the "About" parameter. This is a general-purpose field the designer can use to specify some notes about the grammar.          |
| %About.XML%     | This variable contains the XML encoding of %About%.                                                                                                                 |
| %Author%        | This variable contains the author of the programming language and/or grammar.                                                                                       |
| %Author.XML%    | This variable contains the XML encoding of %Author%.                                                                                                                |
| %CaseSensitive% | This variable contains either True or False - depending on whether the grammar is case sensitive. The field is merely informative and has no effect on the grammar. |
| %Name%          | This variable contains the name of the grammar.                                                                                                                     |
| %Name.XML%      | This variable contains the XML encoding of %Name%.                                                                                                                  |
| %StartSymbol%   | The variable contains index of the grammar's start symbol.                                                                                                          |
| %Version%       | This field contains the version of the grammar. Note that this field is a string, not an integer.                                                                   |
| %Version.XML%   | This variable contains the XML encoding of %Version%.                                                                                                               |

### Generated File Information

| Name             | Description                                                                                                                    |
|------------------|--------------------------------------------------------------------------------------------------------------------------------|
| %OutputFile%     | The value of the %Output-File% variable contains the name of the generated file. The value also contains the file's extension. |
| %OutputFileBase% | This variable contains the name of the generated file without the extension.                                                   |
| %OutputFilePath% | This variable contains the both name and path of the generated file.                                                           |
| %OutputPath%     | This variable contains the folder of the generated file.                                                                       |

## Example

The following displays a template that will output the parameter and file information for the grammar.

```
##PARAMETERS
Name            : %Name%
Version         : %Version%
Author          : %Author%
About           : %About%
Case Sensitive  : %CaseSensitive%
Start Symbol    : %StartSymbol%

Output File Path : %OutputFilePath%
Output Path      : %OutputPath%
Output File      : %OutputFile%
Output File Base : %OutputFileBase%
##END-PARAMETERS
```

 

If the "Simple" example grammar is used, the program template will create the following text:

```
Name           : Simple
Version        : 2.1
Author         : Devin Cook
About          : This is a very simple grammar designed for use in examples
Case Sensitive : False
Start Symbol   : 37

Output File Path : C:\Grammars\Simple.txt
Output Path      : C:\Grammars\
Output File      : Simple.txt
Output File Base : Simple
```

# Symbol Table

## Overview

Since the Compiled Grammar Table file contains the grammar's symbol table, it is often useful to list each symbol, their name and table index, within the skeleton program.. This "list" can be in the form of an enumerated constant definition, case statements, or anything else that the developer needs. The GOLD Parser Builder will scan a template file and insert a list of symbols when it locates a "symbols" block.

Essentially, a Symbol List contains a text block which will be used to create the elements of the list. When a "list" is created, this text block will be printed to the skeleton program for each symbol in the grammar's symbol table. The following diagram shows the format used to denote a Symbol Lists. The meaning of the ##Delimiter field is described below.

## Structure

The ##Symbol-Table block was added in Version 2.5 of the Builder.

```
##SYMBOL-TABLE	
...	
[	##SYMBOLS	
...	
##END-SYMBOLS	]
...	
##END-SYMBOL-TABLE	
```

or

```
##SYMBOLS	
...	
##END-SYMBOLS	
```


## Options

The following tags can be used to enhance the text generated by the skeleton program.

```
[	##ID-CASE	{ ProperCase | Uppercase | Lowercase | None }	]
[	##ID-SEPARATOR	Text	]
[	##ID-SYMBOL-PREFIX	Text	]
[	##ID-RULE-PREFIX	Text	]
[	##DELIMITER	Text	]
```

 

| Name               | Description                                                                                                                                                                                                                                                       |
|--------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| ##ID-CASE          | When the GOLD Parser Builder creates identifiers for each constant, the system can put each in either ProperCase or Uppercase. This value should be set to the standard conventions used in the target language. Lowercase will be supported in the next version. |
| ##ID-SEPARATOR     | For readability, many programming languages allow the use of characters, such as underscores and dashes, to be used in identifiers. The value of this field will used in the constant names.                                                                      |
| ##ID-SYMBOL-PREFIX | The value of this field will be added to the front each generated symbol constant.                                                                                                                                                                                |
| ##ID-RULE-PREFIX   | The value of this field will be added to the front each generated rule constant.                                                                                                                                                                                  |
| ##DELIMITER        | This tag is used to specify the characters used to display lists. This variable is used in the construction of rule lists, symbol lists, and chararacter sets.                                                                                                    |

## Variables

### SYMBOL-TABLE Block

| Name    | Description                                                                                                                                                                                               |
|---------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| %Count% | The Count variable contains the number of symbols in the grammar's Symbol Table. This variable is useful for array declaration or setting the global variables before storing each of the actual symbols. |

### SYMBOLS Block

| Name              | Description                                                                                                                                                                                                                                                            |
|-------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| %Delimiter%       | For each state in the table, this variable is set to the value set with the ##Delimiter tag. For the last item in the list, the value is set to a number of spaces.                                                                                                    |
| %Description%     | This variable contains a friendly description of the rule - using Backus-Naur form. The variable is designed so that the developer can put comments directly into the code that describes the actual content of the rule.                                              |
| %Description.XML% | This variable will display the contents of the Description in XML format.                                                                                                                                                                                              |
| %ID%              | This variable contains a name generated by the GOLD Parser Builder for each symbol in the grammar. The format of the ID is specified by the the template's parameter fields.                                                                                           |
| %ID.Padded%       | When creating a list, the value of each of these variables will contain added spaces so that each identifier is the same width. The variable is primarily used in the construction of enumerated constants or anywhere when the text should "line-up" for readability. |
| %Kind%            | Each symbol in the symbol table contains a "kind" which identifies the classification of the symbol. The value of this variable will match the numeric value stored in the Compiled Grammar Table file.                                                                |
| %Index%           | This variable contains the index of the symbol in the table.                                                                                                                                                                                                           |
| %Name%            | This variable contains the formal name of the symbol.                                                                                                                                                                                                                  |
| %Name.XML%        | This variable contains the XML encoding of %Name%.                                                                                                                                                                                                                     |
| %Value%           | This variable simply contains the index of the rule in the table. This variable has the same value as %Index%.                                                                                                                                                         |
| %Value.Padded%    | Like the ID.Padded variable, each item in a generated list will contain a number of spaces such that each is the same width.                                                                                                                                           |

 

#### Symbol 'Kind' Constants

| Value | Description                                                                                                                                    |
|-------|------------------------------------------------------------------------------------------------------------------------------------------------|
| 0     | Normal Nonterminal                                                                                                                             |
| 1     | Normal Terminal                                                                                                                                |
| 2     | Whitespace Terminal                                                                                                                            |
| 3     | End Character - End of File. This symbol is used to represent the end of the file or the end of the source input.                              |
| 4     | Start of a block quote                                                                                                                         |
| 5     | End of a block quote                                                                                                                           |
| 6     | Line Comment Terminal                                                                                                                          |
| 7     | Error Terminal. If the parser encounters an error reading a token, this kind of symbol can used to differentiate it from other terminal types. |

## Example: Symbol Table

The following displays a template that will output the content of the Symbol Table using formatted text.

```
##SYMBOL-TABLE
Table Count: %Count%
##SYMBOLS
   Symbol %Index%
      Name : %Namee%
      ID   : %ID%
      Value: %Value%
      Kind : %Kind%
##END-SYMBOLS
##END-SYMBOL-TABLE
```

 

If the "Simple" example grammar is used, the program template will create the following text for Symbol #6. The sets before and after #6 were excluded for brevity.

```
Table Count: 39
   .
   .
   .
   Symbol 6
      Name : -
      ID   : Symbol_Minus
      Value: 6
      Kind : 1
```

## Example: Constant Lists

The following are a few examples on how to define various symbol lists. In most cases, only a list of enumerated constants would be defined in template.

 

### C++ Enumerated Constants

```
enum RuleConstants
{
##DELIMITER ','
##SYMBOLS
    %ID% = %Value% %Delimiter% // %Description%
##END-SYMBOLS
};
```
 

### Visual Basic Enumerated Constants

```
Enum RuleConstants
##SYMBOLS
    %ID% = %Value% ' %Description%
##END-SYMBOLS
End Enum
```
# Rule Table

## Overview

A rule list is used by the developer to specify where the Builder will insert a list of rules into the skeleton program. The notation allows the developer to specify anything from an enumerated constant list to a list of "case" statements. The following diagram shows the format used for to denote a Rule List. The notation is almost identical to that of symbol lists.

## Structure

The ##Rule-Table block was added in Version 2.5 of the Builder.

```
##RULE-TABLE	
...	
[	##RULES	
...	
[	##RULE-SYMBOLS	
...	
##END-RULE-SYMBOLS	]
...	
##END-RULES	]
...	
##END-RULE-TABLE
```

or

```
##RULES	
...	
[	##RULE-SYMBOLS	
...	
##END-RULE-SYMBOLS	]
...	
##END-RULES
```

## Options

The following tags can be used to enhance the text generated by the skeleton program.

```
[	##ID-CASE	{ ProperCase | Uppercase | Lowercase | None }	]
[	##ID-SEPARATOR	Text	]
[	##ID-SYMBOL-PREFIX	Text	]
[	##ID-RULE-PREFIX	Text	]
[	##DELIMITER	Text	]
```

| Name               | Description                                                                                                                                                                                                                                                       |
|--------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| ##ID-CASE          | When the GOLD Parser Builder creates identifiers for each constant, the system can put each in either ProperCase or Uppercase. This value should be set to the standard conventions used in the target language. Lowercase will be supported in the next version. |
| ##ID-SEPARATOR     | For readability, many programming languages allow the use of characters, such as underscores and dashes, to be used in identifiers. The value of this field will used in the constant names.                                                                      |
| ##ID-SYMBOL-PREFIX | The value of this field will be added to the front each generated symbol constant.                                                                                                                                                                                |
| ##ID-RULE-PREFIX   | The value of this field will be added to the front each generated rule constant.                                                                                                                                                                                  |
| ##DELIMITER        | This tag is used to specify the characters used to display lists. This variable is used in the construction of rule lists, symbol lists, and chararacter sets.                                                                                                    |

## Variables

### RULE-TABLE Block

| Name    | Description                                                                                                                                                                                         |
|---------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| %Count% | The Count variable contains the number of rules in the grammar's Rule Table. This variable is useful for array declaration or setting the global variables before storing each of the actual rules. |

### RULES Block

| Name               | Description                                                                                                                                                                                                                                                            |
|--------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| %Delimiter%        | For each state in the table, this variable is set to the value set with the ##Delimiter tag. For the last item in the list, the value is set to a number of spaces.                                                                                                    |
| %Description%      | This variable contains a friendly description of the rule - using Backus-Naur form. The variable is designed so that the developer can put comments directly into the code that describes the actual content of the rule.                                              |
| %Description.XML%  | This variable will display the contents of the Description in XML format.                                                                                                                                                                                              |
| %ID%               | This variable contains a name generated by the GOLD Parser Builder for each rule in the grammar. The format of the ID is specified by the the template's parameter fields.                                                                                             |
| %ID.Padded%        | When creating a list, the value of each of these variables will contain added spaces so that each identifier is the same width. The variable is primarily used in the construction of enumerated constants or anywhere when the text should "line-up" for readability. |
| %Index%            | This variable contains the index of the rule in the table.                                                                                                                                                                                                             |
| %NonterminalIndex% | Each rule contains both a head and body. This variable contains the symbol index of the nonterminal that represents the head of the rule.                                                                                                                              |
| %SymbolCount%      | This variable contains the number of symbols that are part of the rule's body. This variable is useful for setting the size of arrays before storing each of the symbols.                                                                                              |
| %Value%            | This variable simply contains the index of the rule in the table. This variable has the same value as %Index%.                                                                                                                                                         |
| %Value.Padded%     | Like the ID.Padded variable, each item in a generated list will contain a number of spaces such that each is the same width.                                                                                                                                           |

### RULE-SYMBOLS Block

| Name          | Description                                                                                                                                                         |
|---------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| %Delimiter%   | For each state in the table, this variable is set to the value set with the ##Delimiter tag. For the last item in the list, the value is set to a number of spaces. |
| %SymbolIndex% | This variable contains the index of the symbol in the grammar's Symbol Table.                                                                                       |

## Example: Rule Table

The following displays a template that will output the content of the Rule Table using formatted text.

```
##RULE-TABLE
Table Count: %Count%
##RULES
   Rule %Index%
      Value: %Value%
      Nonterminal: %NonterminalIndex%
      Description: %Description%
      Symbol Count: %SymbolCount%
      Rule Symbols:
##RULE-SYMBOLS
          %SymbolIndex%
##END-RULE-SYMBOLS
##END-RULES
##END-RULE-TABLE
```

If the "Simple" example grammar is used, the program template will create the following text for Rule #6. The rules before and after #6 were excluded for brevity.

```
Table Count: 28
     .
     .
     .
   Rule 6
      Value: 6
      Nonterminal: 36
      Description: <Statement> ::= if <Expression> then <Statements> end
      Rule Count: 5
      Rule Symbols:
         26
         33
         30
         37
         24
```

## Example: Enumerated Constants

The following are a few examples on how to define various rule lists.

### C++ Enumerated Constants

```
enum RuleConstants
{
##DELIMITER ','
##RULES
    %ID.Padded% = %Value.Padded% %Delimiter% // %Description%
##END-RULES
};
```

### C++ Switch Statement

This example assumes that the value of 'index' contains the index of the rule. The resulting "switch" statement definition contains a list of empty sections - ready for the developer to use.

```
switch (index)
{
##RULES
    case %ID%
       // %Description%
       break;
##END-RULES
}
```

### Visual Basic Enumerated Constants

```
Enum RuleConstants
##RULES
    %ID.Padded% = %Value.Padded% ' %Description%
##END-RULES
End Enum
```

This example assumes that the value of 'Index' contains the index of the rule.

```
Select Case Index
##RULES
    case %ID%
       ' %Description%
##END-RULES
End Select
```

# Chararacter Set Table

## Overview

The Character Set Table is used by the DFA State Table to store the valid characters for each edge in the DFA state machine. The characters in each set are represented by a unsigned 16-bit integer. This allows each set to store any character in the Basic Multilingual Plane of the Unicode Character Set. Each set is sorted.

The following tags were added in Version 2.5 of the Builder.

## Structure

```
##CHAR-SET-TABLE		
...		
[	##CHAR-SETS		
...		
[	##CHARS		
...		
##END-CHARS		]
...		
##END-CHAR-SETS		]
...		
##END-CHAR-SET-TABLE		
```

## Options

The following tags can be used to enhance the text generated by the skeleton program.

```
[	##DELIMITER	Text	]
[	##RANGE-CHARS	Text	]
```

| Name          | Description                                                                                                                                                                                                                                           |
|---------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| ##DELIMITER   | This tag is used to specify the characters used to display lists. This variable is used in the construction of rule lists, symbol lists, and chararacter sets.                                                                                        |
| ##RANGE-CHARS | This tag is used to specify characters that can used to denote a range of characters. For instance, the set '1,2,3,4,10' can be represented with '1..4,10'. This tag is used primarily with the %Chars.RangeList% variable in the ##CHAR-TABLE block. |

## Variables

### CHAR-SET-TABLE Block

| Name    | Description                                                                                                                                                                                              |
|---------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| %Count% | The Count variable contains the number of character sets in in the grammar's Character Set Table. This variable is useful for array declaration or setting the global variables before storing each set. |

### CHAR-SETS Block

| Name              | Description                                                                                                                                                                                                                                             |
|-------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| %CharCount%       | This variable contains the number of characters in the set. It can be used to declare arrays before storing characters using the CHARS block.                                                                                                           |
| %Chars.List%      | This variable contains the numeric values of the character set. The values are delimited by the character specified using the ##Delimiter tag. This value can be used as an alternative to using the CHARS block.                                       |
| %Chars.RangeList% | This variable contains the numeric values of the character set using set ranges. Use the ##RANGE-CHARS tag to specify which character that will be used to create a range of characters.                                                                |
| %Chars.XML%       | The value of this variable contains the characters encoding using XML. Essentially, any character that is does not have value between 32 and 126, will be representing using the &#xxxx; format.                                                        |
| %Delimiter%       | This variable is used to create lists where a delimiter is used between each time. The value of this variable is set with the ##Delimiter option. For the last item in the list, the value of the Delimiter variable will be set to a number of spaces. |
| %Index%           | This variable contains the index of the symbol in the table.                                                                                                                                                                                            |

### CHARS Block

| Name           | Description                                                                                                                                                                                                                                             |
|----------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| %Delimiter%    | This variable is used to create lists where a delimiter is used between each time. The value of this variable is set with the ##Delimiter option. For the last item in the list, the value of the Delimiter variable will be set to a number of spaces. |
| %UnicodeIndex% | Each character contains a unique character code - called a "code point" in the Unicode Character Set. These are the same values stored in the Compiled Grammar Table file.                                                                              |

## Example

The following example displays the content of the Character Set Table using formatted text.

```
##CHAR-SET-TABLE
Table Count: %Count%
##CHAR-SETS
##RANGE-CHARS '..'
##DELIMITER ','
##CHAR-SETS
   Set %Index%
      Character Count   : %CharCount%
      Characters (XML)  : %Chars.XML%
      Characters (List) : %Chars.List%
      Characters (Range): %Chars.RangeList%
      Individual Characters:
##CHARS
         %UnicodeIndex%
##END-CHARS
##END-CHAR-SETS
##END-CHAR-SET-TABLE
```

 

If the "Simple" example grammar is used, the program template will create the following text for Character Set #10. The sets before and after #10 were excluded for brevity.

```
Table Count: 49
   .
   .
   .
   Set 10
      Character Count   : 10
      Characters (XML)  : 0123456789
      Characters (List) : 48, 49, 50, 51, 52, 53, 54, 55, 56, 57
      Characters (Range): 48..57
      Individual Characters:
          48
          49
          50
          51
          52
          53
          54
          55
          56
          57
```

# DFA Table

## Overview

Most parser engines, including the GOLD Parser, use a Determistic Finite Automata (DFA) to implement the tokenizer. This part of the engine scans the input and determines when and if a series of characters can be recognized as a token.

The following tags were added in Version 2.5 of the Builder.

## Structure

```
##DFA-TABLE	
...	
[	##DFA-STATES	
...	
[	##DFA-EDGES	
...	
##END-DFA-EDGES	]
...	
##END-DFA-STATES	]
...	
##END-DFA-TABLE	
```

## Variables

### DFA-TABLE Block

| Name           | Description                                                                                                                                                                                               |
|----------------|-----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| %Count%        | The Count variable contains the number of states in the grammar's DFA State Table. This variable is useful for array declaration or setting the global variables before storing each of the actual rules. |
| %InitialState% | This variable contains the numeric index of the initial state in the DFA State Table.                                                                                                                     |

### DFA-STATES Block

| Name          | Description                                                                                                                                                          |
|---------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| %Delimiter%   | For each state in the table, this variable is set to the value set with the ##Delimiter tag.  For the last item in the list, the value is set to a number of spaces. |
| %AcceptIndex% | If the state can accept a symbol, this varible will contain the symbol's index. If the state cannot accept a symbol, the value will be -1.                           |
| %EdgeCount%   | Each state contains zero or more state transition edges.                                                                                                             |
| %Index%       | This variable contains the index of the state in the table.                                                                                                          |

### DFA-EDGES Block

| Name           | Description                                                                                                                                                        |
|----------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| %Delimiter%    | For each edge in the state, this variable is set to the value set with the ##Delimiter tag. For the last item in the list, the value is set to a number of spaces. |
| %CharSetIndex% | This variable contains the index of the symbol in the grammar's Symbol Table.                                                                                      |
| %Target%       | This variable contains the target state for the edge.                                                                                                              |

## Example

The following displays a template that will output the content of the DFA Table using formatted text.

```
##DFA-TABLE
Table Count: %Count%
Initial State: %InitialState%
##DFA-STATES
   State %Index%
      Accept: %AcceptIndex%
      Edge Count: %EdgeCount%
      Edges:
##DFA-EDGES
         %CharSetIndex% goto %Target%
##END-DFA-EDGES
##END-DFA-STATES
##END-DFA-TABLE
```

If the "Simple" example grammar is used, the program template will create the following text for DFA State #14. The states before and after #14 were excluded for brevity.

```
Table Count: 65
Initial State: 0
   .
   .
   .
   State 14
      Accept: 27
      Edge Count: 2
      Edges:
          24 goto 19
          10 goto 18
```

# LALR Table

## Overview

The LALR State Table is used by the LALR parser which analyzes the syntactic structure of a grammar. Essentially, it reads a series of tokens from the tokenizer (also called a scanner) and then determines when one of the rules are complete.

The following tags were added in Version 2.5 of the Builder.

## Structure

```
##LALR-TABLE	
...	
[	##LALR-STATES	
...	
[	##LALR-ACTIONS	
...	
##END-LALR-ACTIONS	]
...	
##END-LALR-STATES	]
...	
##END-LALR-TABLE	
```

## Variables

### LALR-TABLE Block

| Name           | Description                                                                                                                                                                                                |
|----------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| %Count%        | The Count variable contains the number of states in the grammar's LALR State Table. This variable is useful for array declaration or setting the global variables before storing each of the actual rules. |
| %InitialState% | This variable contains the numeric index of the initial state in the LALR State Table.                                                                                                                     |

### LALR-STATES Block

| Name          | Description                                                                                                                                                        |
|---------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| %Delimiter%   | For each edge in the state, this variable is set to the value set with the ##Delimiter tag. For the last item in the list, the value is set to a number of spaces. |
| %ActionCount% | Each state contains one or more parse actions.                                                                                                                     |
| %Index%       | This variable contains the index of the state in the table.                                                                                                        |

### LALR-ACTIONS Block

| Name          | Description                                                                                                                                                                                                                                                    |
|---------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| %Action%      | In the Compiled Grammar Table file, each action is represented with a numeric constant. These are the same values that are used for the Action variable. The values are displayed below.                                                                       |
| %Action.Name% | This variable will contain a simple text description of each action. The values are displayed below.                                                                                                                                                           |
| %Delimiter%   | For each state in the table, this variable is set to the value set with the ##Delimiter tag. For the last item in the list, the value is set to a number of spaces.                                                                                            |
| %SymbolIndex% | Each action is linked to a symbol. This variable contains the index of the symbol.                                                                                                                                                                             |
| %Value%       | Depending on the value of the Action field, the target will hold different types of information. In the case of a reduce, the value will contain the index of the rule to be reduced. In the case of a shift or goto, the value will contain the target state. |

 

#### Action Details

| Value | Description | Description                                                                                                                                                                                                                                                             |
|-------|-------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 1     | Shift       | This action indicates the symbol is to be shifted. The Target field will contain the index of the state in the LALR State table that the parsing engine will advance to.                                                                                                |
| 2     | Reduce Rule | This action denotes that the parser can reduce a rule. The Target field will contain the index of the rule in the Rule Table.                                                                                                                                           |
| 3     | Goto        | This action is used when a rule is reduced and the parser jumps to the state that represents the shifted nonterminal. The Target field will contain the index of the state in the LALR State table that the parsing engine will jump to after a reduction if completed. |
| 4     | Accept      | When the parser encounters the Accept action for a given symbol, the source text is accepted as correct and complete. In this case, the Target field is not needed and should be ignored.                                                                               |

## Example: LALR Table

The following displays a template that will output the content of the LALR State Table using formatted text.

```
##LALR-TABLE
Table Count: %Count%
Initial State: %InitialState%
##LALR-STATES
   State %Index%
      Action Count : %ActionCount%
      Actions:
##LALR-ACTIONS
          Symbol %SymbolIndex% %Action.Name% %Value%
##END-LALR-ACTIONS
##END-LALR-STATES
##END-LALR-TABLE
```

If the "Simple" example grammar is used, the program template will create the following text for LALR State #4. The states before and after #4 were excluded for brevity.

```
Table Count: 59
Initial State: 0
   .
   .
   .
   State 4
      Action Count: 5
      Actions:
         8 Shift 5
         25 Shift 6
         27 Shift 7
         29 Shift 8
         38 Goto 37
```

# Example: Visual Basic - ActiveX

```
##TEMPLATE-NAME 'Visual Basic - ActiveX DLL'
##LANGUAGE 'Visual Basic'
##ENGINE-NAME 'ActiveX DLL'
##AUTHOR 'Devin Cook'
##FILE-EXTENSION 'bas'
##NOTES
This template creates a Visual Basic program for use with the ActiveX DLL
The code will work with both Visual Basic 5 and 6.
##END-NOTES
##ID-CASE Propercase
##ID-SEPARATOR '_'
##ID-SYMBOL-PREFIX 'Symbol'
##ID-RULE-PREFIX 'Rule'
Option Explicit

Public Parser As New GOLDParserEngine.GOLDParser

Public Enum SymbolConstants
##SYMBOLS
    %ID.Padded% = %Value% ' %Description%
##END-SYMBOLS
End Enum

Enum RuleConstants
##RULES
    %ID.Padded% = %Value% ' %Description%
##END-RULES
End Enum

public Sub DoParse(ByVal Source As String)
   'This procedure starts the GOLD Parser Engine and handles each of the
   'messages it returns. Each time a reduction is made, a new custom object
   'can be created and used to store the rule. Otherwise, the system will use
   'the Reduction object that was returned.
   '
   'The resulting tree will be a pure representation of the language
   'and will be ready to implement.

   Dim Response As GOLDParserEngine.GPMessageConstants
   Dim Result As Object
   Dim Done As Boolean, Success As Boolean       'Controls when we leave the loop

   Success = False    'Unless the program is accepted by the parser

   With Parser
      If .LoadCompiledGrammar(App.Path & "\grammar.cgt") Then
         .OpenTextString Source
         .TrimReductions = True

         Done = False
         Do Until Done
            Response = .Parse()

            Select Case Response
            Case gpMsgLexicalError
               'Cannot recognize token
               Done = True

            Case gpMsgSyntaxError
               'Expecting a different token
                Done = True

            Case gpMsgReduction
               'You can create a new customized object and replace the
               'CurrentReduction with it. This saves memory and allows
               'easier interpretation.
               '
               '   Set .CurrentReduction = Result
               '
               'Of course, you can just let the system create a parse
               'tree of Reduction objects. Remember: The value of the
               'token is accessed through the Data property.

               With .CurrentReduction                 'Easy notation
                  Select Case .ParentRule.TableIndex
##RULES
                  Case %ID%
                     ' %Description%
##END-RULES
                  End Select
               End With

               'Set .CurrentReduction = Result

            Case gpMsgAccept
               'Success!
               'Set Program = .CurrentReduction  'The root node!
               Done = True
               Success = True

            Case gpMsgTokenRead
               'You don't have to do anything here.

            Case gpMsgInternalError
               'INTERNAL ERROR! Something is horribly wrong.
               Done = True

            Case gpMsgNotLoadedError
               'Due to the if-statement above, this case statement should never be true
               Done = True

            Case gpMsgCommentError
               'COMMENT ERROR! Unexpected end of file
               Done = True
            End Select
         Loop
      Else
         'Could not load the CGT file
      End If
   End With

End Sub

Public Sub Setup
   'Call this function before calling DoParse
   Parser.LoadCompiledGrammar(App.Path & "\grammar.cgt")
End Sub
```

# Example: Java - Matthew Hawkins Engine

```
##TEMPLATE-NAME 'Java - Matthew Hawkins Engine'
##LANGUAGE 'Java'
##ENGINE-NAME 'Matthew Hawkins Java Engine'
##AUTHOR 'Matthew Hawkins'
##FILE-EXTENSION 'java'
##NOTES
This template creates a skeleton program for Matthew Hawkins Java GOLD Parser Engine
##END-NOTES
##ID-CASE UPPERCASE
##ID-SEPARATOR '_'
##ID-SYMBOL-PREFIX 'Symbol'
##ID-RULE-PREFIX 'Rule'
import java.io.*;
import goldengine.java.*;

/*
 * Licensed Material - Property of Matthew Hawkins (hawkini@myrealbox.com)
 */

public class MyParser implements GPMessageConstants
{

    private interface SymbolConstants
    {
##SYMBOLS
       final int %ID.Padded% = %Value%;  // %Description%
##END-SYMBOLS
    };

    private interface RuleConstants
    {
##RULES
       final int %ID.Padded% = %Value%;  // %Description%
##END-RULES
    };

   private static BufferedReader buffR;

    /***************************************************************
     * This class will run the engine, and needs a file called config.dat
     * in the current directory. This file should contain two lines,
     * The first should be the absolute path name to the .cgt file, the second
     * should be the source file you wish to parse.
     * @param args Array of arguments.
     ***************************************************************/
    public static void main(String[] args)
    {
       String textToParse = "", compiledGrammar = "";

       try
       {
           buffR = new BufferedReader(new FileReader(new File("./config.dat")));
           compiledGrammar = buffR.readLine();
           textToParse = buffR.readLine();

           buffR.close();
       }
       catch(FileNotFoundException fnfex)
       {
           System.out.println("Config File was not found.\n\n" +
                              "Please place it in the current directory.");
           System.exit(1);
       }
       catch(IOException ioex)
       {
          System.out.println("An error occured while reading config.dat.\n\n" +
                             "Please re-try ensuring the file can be read.");
          System.exit(1);
       }

       GOLDParser parser = new GOLDParser();

       try
       {
          parser.loadCompiledGrammar(compiledGrammar);
          parser.openFile(textToParse);
       }
       catch(ParserException parse)
       {
          System.out.println("**PARSER ERROR**\n" + parse.toString());
          System.exit(1);
       }

       boolean done = false;
       int response = -1;

       while(!done)
       {
          try
            {
                  response = parser.parse();
            }
            catch(ParserException parse)
            {
                System.out.println("**PARSER ERROR**\n" + parse.toString());
                System.exit(1);
            }

            switch(response)
            {
               case gpMsgTokenRead:
                   /* A token was read by the parser. The Token Object can be accessed
                      through the CurrentToken() property:  Parser.CurrentToken */
                   break;

               case gpMsgReduction:
                   /* This message is returned when a rule was reduced by the
                      parse engine. The CurrentReduction property is assigned
                      a Reduction object containing the rule and its related
                      tokens. You can reassign this property to your own customized
                      class. If this is not the case, this message can be ignored
                      and the Reduction object will be used to store the parse tree.*/

                      switch(Parser.CurrentReduction.TableIndex)
                      {
##RULES
                         case %ID%:
                            // %Description%
                            break;
##END-RULES
                      }

                          //Parser.Reduction = //Object you created to store the rule

                    // ************************************** log file
                    System.out.println("gpMsgReduction");
                    Reduction myRed = parser.currentReduction();
                    System.out.println(myRed.getParentRule().getText());
                    // ************************************** end log

                    break;

                case gpMsgAccept:
                    /* The program was accepted by the parsing engine */

                    // ************************************** log file
                    System.out.println("gpMsgAccept");
                    // ************************************** end log

                    done = true;
                    break;

                case gpMsgLexicalError:
                    /* Place code here to handle a illegal or unrecognized token
                       To recover, pop the token from the stack: Parser.PopInputToken */

                    // ************************************** log file
                    System.out.println("gpMsgLexicalError");
                    // ************************************** end log

                    parser.popInputToken();
                    break;

                case gpMsgNotLoadedError:
                    /* Load the Compiled Grammar Table file first. */

                    // ************************************** log file
                    System.out.println("gpMsgNotLoadedError");
                    // ************************************** end log

                    done = true;
                    break;

                case gpMsgSyntaxError:
                    /* This is a syntax error: the source has produced a token that
                       was not expected by the LALR State Machine. The expected
                       tokens are stored into the Tokens() list. To recover, push one of
                       the expected tokens onto the parser's input queue (the first in
                       this case): You should limit the number of times this type of
                       recovery can take place. */

                    done = true;

                    Token theTok = parser.currentToken();
                    System.out.println("Token not expected: " + (String)theTok.getData());

                    // ************************************** log file
                    System.out.println("gpMsgSyntaxError");
                    // ************************************** end log

                    break;

                case gpMsgCommentError:
                    /* The end of the input was reached while reading a comment.
                       This is caused by a comment that was not terminated */

                    // ************************************** log file
                    System.out.println("gpMsgCommentError");
                    // ************************************** end log

                    done = true;

                     break;

                case gpMsgInternalError:
                    /* Something horrid happened inside the parser. You cannot recover */

                    // ************************************** log file
                    System.out.println("gpMsgInternalError");
                    // ************************************** end log

                    done = true;
                    break;
            }
        }
        try
        {
              parser.closeFile();
        }
        catch(ParserException parse)
        {
            System.out.println("**PARSER ERROR**\n" + parse.toString());
            System.exit(1);
        }
    }
}
```