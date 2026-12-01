@echo off
setlocal
if "%~2"=="" (
  echo Usage: run.bat "Assignment Two folder" topics_file [qrels_file]
  exit /b 1
)
cd /d "%~dp0"
set JAR=target\cs7is3-search-1.0.0.jar
echo == 1/4 Building
call mvn -q package || exit /b 1
echo == 2/4 Indexing (takes a few minutes)
java -Xmx3g -jar %JAR% index --docs "%~1" --index index || exit /b 1
echo == 3/4 Searching
if not exist results mkdir results
java -Xmx3g -jar %JAR% search --index index --topics "%~2" --output results\results.txt --numDocs 1000 || exit /b 1
if "%~3"=="" (
  echo == 4/4 No qrels given, skipping evaluation. Results: results\results.txt
  exit /b 0
)
echo == 4/4 Evaluating
where trec_eval >nul 2>nul && (trec_eval -m map -m P.5,10,20 -m ndcg_cut.10,20 -m recall.1000 "%~3" results\results.txt) || (python scripts\evaluate.py "%~3" results\results.txt)
