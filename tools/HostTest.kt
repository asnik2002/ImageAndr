import com.asnik.photoexplorer.core.CoreCases
fun main(){var pass=0;var fail=0;CoreCases.cases().forEach{(name,test)->try{test();println("PASS $name");pass++}catch(e:Throwable){println("FAIL $name: ${e.message}");fail++}};println("TOTAL PASS=$pass FAIL=$fail");check(fail==0)}
