3.2. Program Templates 

3.2.1. Overview 

One of the key obstacles for those using a specific implementation of the Engine is interacting 
with a table of rules and symbols. Each rule and symbol is uniquely identified by a table index. If a rule, for 
instance, has an index of 10 in the parse tables, the developer must use this value in their programs.  
Manually typing each constant definition can be both tedious and problematic - given that a single 
incorrect constant could be difficult to debug. For most programming languages and scripting languages, 
the number of rules can easily exceed a hundred. 

Program Templates are designed to resolve this issue. Essentially, program templates are a type of 
tool designed to help the programmer create a "skeleton program" which contains the source code that is 
necessary to use a particular implementation of the Engine. For instance, if an Engine is created for the 
Java Programming Language, a Program Template can be used to create a basic skeleton program to use it. 
This skeleton program would contain the necessary declarations and function calls to the Engine. In other 
words, Program Templates help a programmer use an Engine. 
       
When a developer creates a new implementation of the Engine, they can create a template 
containing the bare-minimum code needed to interact with it. Of course, programmers who use a particular 
implementation of the Engine can create their own templates for whatever reason they need. 

Some implementations of the Engine can work with multiple programming languages. These 
include, for instance, a version created and compiled to a Microsoft ActiveX (COM) object. This can be 
"plugged" into various development suites such as Microsoft Visual Basic 6, Microsoft C++ 6 and Borland 
Delphi 7. 
       
A number of program templates can be created for this single Engine for different programming 
languages. The ActiveX implementation mentioned above, could have at least three: one for Visual Basic, 
one for Visual C++ and another for Delphi. 
       
Program templates are implemented as simple text files that contain a number of preprocessor- 
type tags. These tags are used to designate template attributes and to mark where lists will be inserted 
containing the grammar's symbols and rules. The format of the tags designed to be versatile so that the they 
can be used to create lists of constants, case statements, or whatever the developer needs.  

This tool is integrated into the Builder Application, but, in reality, this tool could be implemented 
separately. In future implementations of the Builder – such as a command-line version for UNIX – the 
program template functional could be implemented as a separate application. In this case, the application 
would use a Compiled Grammar Table file as input. 

3.2.2. Parameters 

There are a number of preprocessor fields in each template which contain information about the 
implementation programming language, Engine name, author and instructions on how to create identifier 
names. The order of each field is unimportant, but all should be located at the start of the template file.  
 
Most of the fields are informative and have no effect on how the skeleton program is created. 
However, the fields that are related to the format of the identifiers are important. The following diagram 
displays the syntax for the parameter fields. 
      
```
##TEMPLATE-NAME Template-Name

##LANGUAGE    ProgName
##ENGINE-NAME  Engine-Name
##AUTHOR     Author-Name
##FILE-EXTENSION Extension
##NOTES
... 

##END-NOTES

##ID-CASE     ( ProperCase | Uppercase )
##ID-SEPARATOR   Text           
##ID-SYMBOL-PREFIX Text           
##ID-RULE-PREFIX  Text           
```
Figure 3-8. Parameter Syntax  
                                                                     81 
3.2.2.1. Template-Name Field 

This field sets the formal name for the template. The name of the programming language and 
engine can be part of the template name as well as features of the template itself, but this is entirely up to 
the developer. 
 
3.2.2.2. Language Field 

This field contains the name of the template's programming language. The field is merely 
informative. 
  
3.2.2.3. Engine-Name

The Engine-Name field designates the name of the specific implementation of the Engine that the 
template is designed for. Currently the field is merely informative, but in the future it may be used to 
categorize templates. 
  
3.2.2.4. Author Field 
This field designates the name of the template's author. It is merely informative. 
 
3.2.2.5. File-Extension Field 
When a skeleton program is created, the file will be saved with this extension. 
 
3.2.2.6. Notes ... End-Notes Block 

The Notes block allows the developer to describe the template in detail and add any information 
that can help the user. This can include, for instance, specific information about the template such as 
declared objects and dependencies. 
 
3.2.2.7. ID-Case Field 
When the GOLD Parser Builder creates identifiers for each constant (described below), the system 
can put each in either Proper Case or Uppercase. This value should be set to the standard conventions used 
in the programming language used to implement the Engine. 

3.2.2.8. ID-Separator Field 
For readability, many programming languages allow the use of characters, such as underscores 
and dashes, to be used in identifiers. The value of this field will be used in the constant names. 

3.2.2.9. ID-Symbol-Prefix Field 
The value of this field will be added to the front of each generated symbol constant. 
 
3.2.2.10. ID-Rule-Prefix Field 
The value of this field will be added to the front of each generated rule constant. 

3.2.2.11. Example 

```
##TEMPLATE-NAME 'Visual Basic - ActiveX DLL' 
##LANGUAGE 'Visual Basic' 
##ENGINE-NAME 'ActiveX DLL' 
##AUTHOR 'Devin Cook'  
##FILE-EXTENSION 'bas' 
##NOTES 
This template creates a Visual Basic skeleton program for 
use with the ActiveX DLL. The code will work with both  
Visual Basic 5 and 6. 
##END-NOTES 
##ID-CASE Propercase 
##ID-SEPARATOR '_' 
##ID-SYMBOL-PREFIX 'Symbol' 
##ID-RULE-PREFIX 'Rule' 
```
 
3.2.3. Lists 

3.2.3.1. Symbol Lists 

Since the Compiled Grammar Table file contains the grammar's symbol table, it is often useful to 
list each symbol, their name and table index, within the skeleton program.. This "list" can be in the form of 
an enumerated constant definition, case statements, or anything else that the developer needs. The GOLD 
Parser Builder will scan a template file and insert a list of symbols when it locates a "symbols" block.  

Essentially, a Symbol List contains a text block which will be used to create the elements of the 
list. When a "list" is created, this text block will be printed to the skeleton program for each symbol in the 
grammar's symbol table. The following diagram shows the format used to denote a Symbol Lists. The 
meaning of the ##Delimiter field is described below. 

```
##SYMBOLS 
[ ##DELIMITER Value ]  
... 
##END-SYMBOLS 
```
Figure 3-9. Symbol List Syntax 
       
Each time the text block is printed, a number of local "variables" will set to the corresponding 
value within the symbol table. The meaning of each variable is described in section 3.2.5.  

3.2.3.2. Rule List 

A rule list is used by the developer to specify where the Builder will insert a list of rules into the 
skeleton program. The notation allows the developer to specify anything from an enumerated constant list 
to a list of "case" statements. The following diagram shows the format used for to denote a Rule List. The 
notation is almost identical to that of symbol lists. 

```
##RULES 
[ ##DELIMITER Value ]  
... 
##END-RULES 
```
Figure 3-10. Rule List Syntax 

3.2.3.3. List Variables 
 
When the Builder creates a symbol list or rule list the developer can specify a number of variables 
within the program template. The list field will create multiple rows for each item in the list. Each variable 
will, consequently, be set to the appropriate value for each item in the list. All variables are delimited by 
percent signs "%". 
 
3.2.3.3.1. %ID% Variable 

For each iteration in a Symbol List or Rule List, the value of this variable will contain a unique 
identifier generated by the Builder application. The content of the value will follow the de-facto standard 
used for identifiers in most programming languages – namely, an alphabet character followed by zero or 
more alphanumeric characters. The value of the ID variable is also dictated by the template parameters 
described above.  

3.2.3.3.2. %Value% Variable 

This variable simply contains the decimal-value index for the symbol or rule within their 
respective tables.  
 
3.2.3.3.3. %Delimiter% Variable 

This variable is used to create lists where a delimiter is used between each item. The value of this 
variable is set with the ##Delimiter option. For the last item in the list, the value of the Delimiter variable 
will be set to an empty string. 
 
3.2.3.3.4. %Description% Variable

The identifier generated by the Builder may not be able to describe the symbol or rule in enough 
detail to aid the developer. As a result, the Description variable is used to insert comments into the 
generated program. Basically, the value of the variable will match the format used to define the symbol or 
rule in the original grammar. In the case of symbols, nonterminals will be delimited by angle-brackets and 
terminals will be delimited by single quotes if needed. For Rules, the text will contain the Backus-Naur 
Form representation of the rule. 
 
3.2.3.3.5. %Description.XML% Variable

In the case with the .NET languages, such as Visual Basic .NET and C#, a hypertext version of the 
description can be used to create inline documentation. The content of this variable is essentially identical 
to that of the normal description variable. However, in this case, the formatting of the text follows the XML 
encoding. For instance, if a variable contains the value "<Statement>" in the description field, this variable 
will contain "&lt;Statement&gt;". 

3.2.3.4. Examples 
 
3.2.3.4.1. Overview 
The following examples demonstrate the text created for Symbol Lists and Rule Lists. To give the 
examples meaningful results, each makes use of the grammar listed below.  

```
<Stms> ::= <Stm> <Stms>  
    | <Stm> 
 
<Stm> ::= if <Exp> then <Stms> end 
    | Read Id 
    | Write <Exp> 
 
<Exp> ::= Id '+' <Exp> 
    | Id '-' <Exp> 
    | Id 
```
 
 
3.2.3.4.2. C++ Enumerated Constants 
      
```
enum SymbolConstants 
{ 
 ##SYMBOLS 
 ##DELIMITER ',' 
  %ID% = %Value%%Delimiter% // %Description% 
 ##END-SYMBOLS 
}; 
 
enum RuleConstants 
{ 
 ##RULES 
 ##DELIMITER ',' 
  %ID% = %Value%%Delimiter% // %Description% 
 ##END-RULES 
}; 
```

```
enum SymbolConstants 
{ 
 SYMBOL_EOF    = 0, // (EOF) 
 SYMBOL_ERROR   = 1, // (Error) 
 SYMBOL_WHITESPACE = 2, // (Whitespace) 
 SYMBOL_MINUS   = 3, // '-' 
 SYMBOL_PLUS    = 4, // '+' 
 SYMBOL_END    = 5, // end 
 SYMBOL_ID     = 6, // Id 
 SYMBOL_IF     = 7, // if 
 SYMBOL_READ    = 8, // Read 
 SYMBOL_THEN    = 9, // then 
 SYMBOL_WRITE   = 10, // Write 
 SYMBOL_EXP    = 11, // <Exp> 
 SYMBOL_STM    = 12, // <Stm> 
 SYMBOL_STMS    = 13 // <Stms> 
}; 
 
enum RuleConstants 
 { 
 RULE_STMS      = 0, // <Stms> ::= <Stm> <Stms> 
 RULE_STMS2      = 1, // <Stms> ::= <Stm> 
 RULE_STM_IF_THEN_END = 2, // <Stm> ::= if <Exp> then <Stms> end 
 RULE_STM_READ_ID   = 3, // <Stm> ::= Read Id 
 RULE_STM_WRITE    = 4, // <Stm> ::= Write <Exp> 
 RULE_EXP_ID_PLUS   = 5, // <Exp> ::= Id '+' <Exp> 
 RULE_EXP_ID_MINUS  = 6, // <Exp> ::= Id '-' <Exp> 
 RULE_EXP_ID     = 7 // <Exp> ::= Id 
 }; 
```
 
 
3.2.3.4.3. C++ Switch Statement 

This example assumes that the value of 'index' contains the index of the rule 
 
```
switch (index) 
{ 
##RULES 
 case %ID% : 
  // %Description% 
  break; 

##END-RULES 
} 
```
                       
```
switch (index) 
{ 
  case RULE_STMS       
   // <Stms> ::= <Stm> <Stms> 
   break; 
 
  case RULE_STMS2        
   // <Stms> ::= <Stm> 
   break; 
 
  case RULE_STM_IF_THEN_END 
   // <Stm> ::= if <Exp> then <Stms> end 
   break; 
 
  case RULE_STM_READ_ID     
   // <Stm> ::= Read Id 
   break; 
 
  case RULE_STM_WRITE      
   // <Stm> ::= Write <Exp> 
   break; 
 
  case RULE_EXP_ID_PLUS     
   // <Exp> ::= Id '+' <Exp> 
   break; 
 
  case RULE_EXP_ID_MINUS     
   // <Exp> ::= Id '-' <Exp> 
   break; 
 
  case RULE_EXP_ID        
   // <Exp> ::= Id 
   break; 
 
}; 
```

3.2.3.4.4. Visual Basic Enumerated Constants 

```
Enum SymbolsConstants 
##SYMBOLS 
 %ID% = %Value% ' %Description% 
##END-SYMBOLS 
End Enum 
 
Enum RuleConstants 
##RULES 
 %ID% = %Value% ' %Description% 
##END-RULES 
End Enum 
```
 
```
Enum SymbolConstants 
 Symbol_Eof    = 0  ' (EOF) 
 Symbol_Error   = 1  ' (Error) 
 Symbol_Whitespace = 2  ' (Whitespace) 
 Symbol_Minus   = 3  ' '-' 
 Symbol_Plus    = 4  ' '+' 
 Symbol_End    = 5  ' end 
 Symbol_Id     = 6  ' Id 
 Symbol_If     = 7  ' if 
 Symbol_Read    = 8  ' Read 
 Symbol_Then    = 9  ' then 
 Symbol_Write   = 10 ' Write 
 Symbol_Exp    = 11 ' <Exp> 
 Symbol_Stm    = 12 ' <Stm> 
 Symbol_Stms    = 13 ' <Stms> 
End Enum 
 
Enum RuleConstants 
 Rule_Stms      = 0 ' <Stms> ::= <Stm> <Stms> 
 Rule_Stms2      = 1 ' <Stms> ::= <Stm> 
 Rule_Stm_If_Then_End = 2 ' <Stm> ::= if <Exp> then <Stms> end 
 Rule_Stm_Read_Id   = 3 ' <Stm> ::= Read Id 
 Rule_Stm_Write    = 4 ' <Stm> ::= Write <Exp> 
 Rule_Exp_Id_Plus   = 5 ' <Exp> ::= Id '+' <Exp> 
 Rule_Exp_Id_Minus  = 6 ' <Exp> ::= Id '-' <Exp> 
 Rule_Exp_Id     = 7 ' <Exp> ::= Id 
End Enum 
```

3.2.3.4.5. Visual Basic Select Case Statement 

This example assumes that the value of 'Index' contains the index of the rule.  
 
```
Select Case Index 
##RULES 
  Case %ID%  
   ' %Description% 
##END-RULES 
End Select 
```

```
Select Case Index             
 Case Rule_Stms  
  ' <Stms> ::= <Stm> <Stms>  
       
 Case Rule_Stms2 
  ' <Stms> ::= <Stm> 

 Case Rule_Stm_If_Then_End 
  ' <Stm> ::= if <Exp> then <Stms> end 
 
 Case Rule_Stm_Read_Id  
  ' <Stm> ::= Read Id 

 Case Rule_Stm_Write 
  ' <Stm> ::= Write <Exp> 

 Case Rule_Exp_Id_Plus   
  ' <Exp> ::= Id '+' <Exp> 
 
 Case Rule_Exp_Id_Minus  
  ' <Exp> ::= Id '-' <Exp>  

 Case Rule_Exp_Id    
  ' <Exp> ::= Id 
End Select
```
