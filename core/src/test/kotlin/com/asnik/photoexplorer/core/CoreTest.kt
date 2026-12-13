package com.asnik.photoexplorer.core
import org.junit.Test
class CoreTest { @Test fun regression(){CoreCases.cases().forEach{(name,test)->try{test()}catch(e:Throwable){throw AssertionError(name,e)}}} }
